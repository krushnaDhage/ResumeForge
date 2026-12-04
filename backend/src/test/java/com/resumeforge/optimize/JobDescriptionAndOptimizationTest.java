package com.resumeforge.optimize;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.resumeforge.config.CacheSupport;
import com.resumeforge.config.ResumeForgeProperties;
import com.resumeforge.exception.UnverifiedClaimException;
import com.resumeforge.jd.JobAnalysisResult;
import com.resumeforge.jd.JobDescriptionAnalyzerService;
import com.resumeforge.jd.JobDescriptionRepository;
import com.resumeforge.match.DefaultSemanticMatchProvider;
import com.resumeforge.match.MatchReport;
import com.resumeforge.match.ResumeMatchService;
import com.resumeforge.profile.CandidateProfileData;
import com.resumeforge.profile.VerifiedProfileSeeder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class JobDescriptionAndOptimizationTest {

    @Mock
    private JobDescriptionRepository jdRepository;

    private final VerifiedProfileSeeder seeder = new VerifiedProfileSeeder();
    private final ObjectMapper objectMapper = new ObjectMapper();

    private JobDescriptionAnalyzerService createAnalyzer() {
        ResumeForgeProperties props = new ResumeForgeProperties(null, new ResumeForgeProperties.Redis(false, 30), null, null);
        return new JobDescriptionAnalyzerService(jdRepository, objectMapper, new CacheSupport(null, props, objectMapper));
    }

    private ResumeMatchService createMatchService() {
        ResumeForgeProperties props = new ResumeForgeProperties(null, null, new ResumeForgeProperties.Ai(false, "", "", "", ""), null);
        return new ResumeMatchService(new DefaultSemanticMatchProvider(props, objectMapper));
    }

    @Test
    void separatesRequiredVsPreferredAndNormalizesAbbreviations() {
        String jd = """
                Required Qualifications:
                - B.Tech in Information Technology or CS, CGPA >= 8.0, graduating 2028
                - Strong Core Java, Spring Boot, Postgres, Redis, Docker, JUnit, DSA
                Preferred Qualifications:
                - Experience with k8s, Apache Kafka, AWS
                """;

        JobAnalysisResult result = createAnalyzer().analyzeDeterministic("Acme FinTech", "Java Backend Intern", jd);

        assertThat(result.requiredSkills()).contains("Java", "Spring Boot", "PostgreSQL", "Redis", "Docker", "JUnit");
        assertThat(result.preferredSkills()).contains("Kubernetes", "Apache Kafka");
        assertThat(result.detectedAbbreviations()).containsEntry("POSTGRES", "PostgreSQL");
        assertThat(result.detectedAbbreviations()).containsEntry("K8S", "Kubernetes");
        assertThat(result.targetGraduationYears()).contains("2028");
        assertThat(result.educationRequirement().minimumCgpa()).isEqualTo(8.0);
    }

    @Test
    void enforcesAntiFabricationAndPreservesInternEvalNotDeployed() {
        String jdText = """
                Required: Java, Spring Boot, PostgreSQL, Redis, Docker, JUnit, Kubernetes
                Preferred: AWS
                """;
        JobAnalysisResult job = createAnalyzer().analyzeDeterministic("CloudScale", "Java Backend Developer", jdText);
        ResumeMatchService matchService = createMatchService();
        ResumeOptimizationService optimizationService = new ResumeOptimizationService(matchService);
        CandidateProfileData baseline = seeder.buildVerifiedBaseline();

        // Unapproved claim ("Kubernetes") must be blocked when enforceApprovalGate = true
        assertThatThrownBy(() -> optimizationService.optimize(
                baseline, job, TargetTrack.JAVA_BACKEND, List.of("Kubernetes"), List.of(), true
        )).isInstanceOf(UnverifiedClaimException.class);

        // Normal optimization preserves InternEval NOT_DEPLOYED and adds disclaimer
        OptimizationResult opt = optimizationService.optimize(
                baseline, job, TargetTrack.JAVA_BACKEND, List.of(), List.of(), true
        );

        assertThat(opt.beforeMatch().scoreDisclaimer()).isEqualTo(MatchReport.STANDARD_DISCLAIMER);
        assertThat(opt.beforeMatch().missingRequiredSkills()).contains("Kubernetes");
        assertThat(opt.optimizedProfile().skills())
                .extracting(CandidateProfileData.SkillEntry::name)
                .doesNotContain("Kubernetes");

        CandidateProfileData.ProjectEntry internEval = opt.optimizedProfile().projects().stream()
                .filter(p -> p.name().equals("InternEval"))
                .findFirst()
                .orElseThrow();
        assertThat(internEval.deploymentStatus()).isEqualTo(CandidateProfileData.DeploymentStatus.NOT_DEPLOYED);
    }
}
