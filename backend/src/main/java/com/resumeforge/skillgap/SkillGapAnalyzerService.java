package com.resumeforge.skillgap;

import com.resumeforge.jd.JobAnalysisResult;
import com.resumeforge.jd.JobDescriptionAnalyzerService;
import com.resumeforge.jd.SkillTaxonomy;
import com.resumeforge.match.MatchReport;
import com.resumeforge.match.ResumeMatchService;
import com.resumeforge.profile.CandidateProfileData;
import com.resumeforge.profile.MasterProfileService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class SkillGapAnalyzerService {

    private final MasterProfileService profileService;
    private final JobDescriptionAnalyzerService jobService;
    private final ResumeMatchService matchService;

    public SkillGapAnalyzerService(
            MasterProfileService profileService,
            JobDescriptionAnalyzerService jobService,
            ResumeMatchService matchService
    ) {
        this.profileService = profileService;
        this.jobService = jobService;
        this.matchService = matchService;
    }

    public SkillGapReport analyze(Long jobDescriptionId) {
        CandidateProfileData profile = profileService.getActiveProfileData();
        var jd = jobService.getById(jobDescriptionId);
        return analyze(profile, jd.analysis());
    }

    public SkillGapReport analyze(CandidateProfileData profile, JobAnalysisResult job) {
        MatchReport match = matchService.evaluate(profile, job);
        List<SkillGapReport.LearningPriority> priorities = new ArrayList<>();

        for (String missingReq : match.missingRequiredSkills()) {
            priorities.add(new SkillGapReport.LearningPriority(
                    missingReq,
                    SkillTaxonomy.categoryFor(missingReq),
                    "CRITICAL_REQUIRED",
                    "Listed as a required skill in " + job.companyName() + " (" + job.jobTitle() + ") and absent from verified Master Profile.",
                    actionAdviceFor(missingReq)
            ));
        }

        for (String missingPref : match.missingPreferredSkills()) {
            priorities.add(new SkillGapReport.LearningPriority(
                    missingPref,
                    SkillTaxonomy.categoryFor(missingPref),
                    "PREFERRED_BONUS",
                    "Listed as a preferred/bonus skill in the job description.",
                    actionAdviceFor(missingPref)
            ));
        }

        List<SkillGapReport.ProjectImprovementSuggestion> projectSuggestions =
                buildProjectSuggestions(profile, match.missingRequiredSkills(), match.missingPreferredSkills());

        return new SkillGapReport(
                job.companyName(),
                job.jobTitle(),
                priorities,
                projectSuggestions,
                "Missing skills are NEVER automatically added to your resume. Complete the learning/project work first, then verify and update your Master Profile."
        );
    }

    private List<SkillGapReport.ProjectImprovementSuggestion> buildProjectSuggestions(
            CandidateProfileData profile,
            List<String> missingReq,
            List<String> missingPref
    ) {
        List<String> allMissing = new ArrayList<>(missingReq);
        allMissing.addAll(missingPref);
        List<SkillGapReport.ProjectImprovementSuggestion> suggestions = new ArrayList<>();

        for (CandidateProfileData.ProjectEntry project : profile.projects()) {
            String lowerName = project.name().toLowerCase(Locale.ROOT);
            String status = project.deploymentStatus().name();

            if (project.deploymentStatus() == CandidateProfileData.DeploymentStatus.NOT_DEPLOYED) {
                suggestions.add(new SkillGapReport.ProjectImprovementSuggestion(
                        project.name(),
                        status,
                        "Deployment & CI/CD",
                        "Containerize " + project.name() + " with Docker and deploy to a staging environment (e.g., AWS EC2/ECS) with GitHub Actions CI before claiming deployment on your resume."
                ));
            }

            if (lowerName.contains("banking") || lowerName.contains("fraud")) {
                for (String skill : allMissing) {
                    String sLower = skill.toLowerCase(Locale.ROOT);
                    if (sLower.contains("kafka") || sLower.contains("microservices")) {
                        suggestions.add(new SkillGapReport.ProjectImprovementSuggestion(
                                project.name(), status, skill,
                                "Extract fraud scoring into an asynchronous event consumer using " + skill + " for decoupled transaction auditing."
                        ));
                    } else if (sLower.contains("spring security") || sLower.contains("rest")) {
                        suggestions.add(new SkillGapReport.ProjectImprovementSuggestion(
                                project.name(), status, skill,
                                "Add JWT/RBAC authentication and documented OpenAPI REST endpoints with integration tests."
                        ));
                    } else if (sLower.contains("kubernetes") || sLower.contains("ci/cd")) {
                        suggestions.add(new SkillGapReport.ProjectImprovementSuggestion(
                                project.name(), status, skill,
                                "Add a GitHub Actions pipeline running JUnit tests and building the Docker image automatically."
                        ));
                    }
                }
            } else if (lowerName.contains("mcdm")) {
                for (String skill : allMissing) {
                    String sLower = skill.toLowerCase(Locale.ROOT);
                    if (sLower.contains("typescript") || sLower.contains("tailwind") || sLower.contains("react")) {
                        suggestions.add(new SkillGapReport.ProjectImprovementSuggestion(
                                project.name(), status, skill,
                                "Add typed API contracts and interactive sensitivity-analysis charts across the 19 MCDM methods."
                        ));
                    } else if (sLower.contains("redis") || sLower.contains("system design")) {
                        suggestions.add(new SkillGapReport.ProjectImprovementSuggestion(
                                project.name(), status, skill,
                                "Cache repeated decision-matrix evaluations in Redis and document API rate/throughput benchmarks."
                        ));
                    }
                }
            }
        }

        if (suggestions.isEmpty() && !allMissing.isEmpty() && !profile.projects().isEmpty()) {
            String firstProject = profile.projects().get(0).name();
            String firstStatus = profile.projects().get(0).deploymentStatus().name();
            suggestions.add(new SkillGapReport.ProjectImprovementSuggestion(
                    firstProject,
                    firstStatus,
                    allMissing.get(0),
                    "Build a verifiable module or automated test suite in " + firstProject + " demonstrating " + allMissing.get(0) + "."
            ));
        }

        return suggestions;
    }

    private String actionAdviceFor(String skill) {
        return switch (skill) {
            case "Kubernetes" -> "Practice writing Deployment, Service, and ConfigMap manifests for a containerized Spring Boot service.";
            case "Apache Kafka" -> "Implement a producer/consumer event pipeline with dead-letter topic handling and integration tests.";
            case "System Design" -> "Review caching, database indexing, rate limiting, and horizontal scaling patterns for backend services.";
            case "CI/CD" -> "Configure GitHub Actions to run Maven tests, static checks, and Docker builds on every commit.";
            case "Microservices" -> "Design bounded-context REST services with clean DTO contracts, health checks, and observability.";
            case "TypeScript" -> "Convert a React frontend module to strict TypeScript interfaces aligned with backend DTOs.";
            default -> "Build a small hands-on prototype or feature in an existing repository and cover it with tests before adding to Master Profile.";
        };
    }
}
