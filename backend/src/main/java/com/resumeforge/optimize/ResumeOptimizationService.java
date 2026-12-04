package com.resumeforge.optimize;

import com.resumeforge.exception.UnverifiedClaimException;
import com.resumeforge.jd.JobAnalysisResult;
import com.resumeforge.jd.SkillTaxonomy;
import com.resumeforge.match.MatchReport;
import com.resumeforge.match.ResumeMatchService;
import com.resumeforge.profile.CandidateProfileData;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class ResumeOptimizationService {

    private final ResumeMatchService matchService;

    public ResumeOptimizationService(ResumeMatchService matchService) {
        this.matchService = matchService;
    }

    public OptimizationResult optimize(
            CandidateProfileData masterProfile,
            JobAnalysisResult job,
            TargetTrack track,
            List<String> proposedNewClaims,
            List<String> approvedClaims,
            boolean enforceApprovalGate
    ) {
        TargetTrack effectiveTrack = track != null
                ? track
                : TargetTrack.fromStringOrDefault(job.inferredTrack(), TargetTrack.SDE);

        Set<String> verifiedTokens = new HashSet<>(masterProfile.allVerifiedTokensLower());
        Set<String> approvedSet = approvedClaims == null
                ? Set.of()
                : approvedClaims.stream().map(c -> c.trim().toLowerCase(Locale.ROOT)).collect(Collectors.toSet());

        List<String> pendingApprovals = new ArrayList<>();
        List<CandidateProfileData.SkillEntry> approvedExtraSkills = new ArrayList<>();

        if (proposedNewClaims != null) {
            for (String claim : proposedNewClaims) {
                if (claim == null || claim.isBlank()) continue;
                String normalized = claim.trim();
                boolean alreadyVerified = verifiedTokens.contains(normalized.toLowerCase(Locale.ROOT));
                boolean explicitlyApproved = approvedSet.contains(normalized.toLowerCase(Locale.ROOT));
                if (!alreadyVerified && !explicitlyApproved) {
                    pendingApprovals.add(normalized);
                } else if (explicitlyApproved && !alreadyVerified) {
                    approvedExtraSkills.add(new CandidateProfileData.SkillEntry(
                            SkillTaxonomy.categoryFor(normalized), normalized, true
                    ));
                }
            }
        }

        if (enforceApprovalGate && !pendingApprovals.isEmpty()) {
            throw new UnverifiedClaimException(
                    "New factual claims require explicit user approval before optimizing or generating a resume.",
                    pendingApprovals
            );
        }

        MatchReport beforeMatch = matchService.evaluate(masterProfile, job);
        List<OptimizationResult.SectionDiff> diffs = new ArrayList<>();
        List<String> notes = new ArrayList<>();

        // 1. Optimize headline strictly from verified role/track context
        String originalHeadline = masterProfile.personalInfo().headline();
        String optimizedHeadline = buildTrackHeadline(masterProfile, effectiveTrack);
        if (!Objects.equals(originalHeadline, optimizedHeadline)) {
            diffs.add(new OptimizationResult.SectionDiff(
                    "Headline",
                    "Target Profile Alignment",
                    originalHeadline,
                    optimizedHeadline,
                    "Aligned headline strictly with verified education/skills for " + effectiveTrack.getDisplayLabel()
            ));
        }
        CandidateProfileData.PersonalInfo optInfo = new CandidateProfileData.PersonalInfo(
                masterProfile.personalInfo().fullName(),
                optimizedHeadline,
                masterProfile.personalInfo().email(),
                masterProfile.personalInfo().phone(),
                masterProfile.personalInfo().location(),
                masterProfile.personalInfo().linkedinUrl(),
                masterProfile.personalInfo().githubUrl(),
                masterProfile.personalInfo().portfolioUrl(),
                masterProfile.personalInfo().leetcodeUrl()
        );

        // 2. Prioritize verified skills matching JD & track
        List<CandidateProfileData.SkillEntry> allVerifiedSkills = new ArrayList<>(
                masterProfile.skills().stream().filter(CandidateProfileData.SkillEntry::verified).toList()
        );
        allVerifiedSkills.addAll(approvedExtraSkills);

        Set<String> jdKeywordsLower = job.allTechnicalKeywords().stream()
                .map(k -> SkillTaxonomy.normalize(k).toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());

        List<CandidateProfileData.SkillEntry> prioritizedSkills = allVerifiedSkills.stream()
                .sorted(Comparator.comparingInt((CandidateProfileData.SkillEntry s) ->
                        scoreSkillRelevance(s.name(), jdKeywordsLower, effectiveTrack)).reversed())
                .toList();

        if (!prioritizedSkills.isEmpty()) {
            String origSkillsStr = masterProfile.skills().stream().map(CandidateProfileData.SkillEntry::name).collect(Collectors.joining(", "));
            String optSkillsStr = prioritizedSkills.stream().map(CandidateProfileData.SkillEntry::name).collect(Collectors.joining(", "));
            if (!origSkillsStr.equals(optSkillsStr)) {
                diffs.add(new OptimizationResult.SectionDiff(
                        "Technical Skills",
                        "Skill Ordering",
                        origSkillsStr,
                        optSkillsStr,
                        "Prioritized verified skills that match JD required/preferred keywords and " + effectiveTrack.getDisplayLabel() + " focus."
                ));
            }
        }

        // 3. Rank and refine verified projects without fabricating metrics or deployment status
        List<CandidateProfileData.ProjectEntry> rankedProjects = masterProfile.projects().stream()
                .filter(CandidateProfileData.ProjectEntry::verified)
                .sorted(Comparator.comparingInt((CandidateProfileData.ProjectEntry p) ->
                        scoreProjectRelevance(p, jdKeywordsLower, effectiveTrack)).reversed())
                .map(p -> optimizeProject(p, jdKeywordsLower, effectiveTrack, diffs))
                .toList();

        // 4. Rank and refine verified experience (if present)
        List<CandidateProfileData.ExperienceEntry> rankedExperience = masterProfile.experience().stream()
                .filter(CandidateProfileData.ExperienceEntry::verified)
                .map(e -> optimizeExperience(e, jdKeywordsLower, diffs))
                .toList();

        // 5. Prioritize achievements & positions
        List<CandidateProfileData.AchievementEntry> achievements = masterProfile.achievements().stream()
                .filter(CandidateProfileData.AchievementEntry::verified)
                .toList();
        List<CandidateProfileData.PositionEntry> positions = masterProfile.positionsOfResponsibility().stream()
                .filter(CandidateProfileData.PositionEntry::verified)
                .toList();
        List<CandidateProfileData.CertificationEntry> certs = masterProfile.certifications().stream()
                .filter(CandidateProfileData.CertificationEntry::verified)
                .toList();

        CandidateProfileData optimizedProfile = new CandidateProfileData(
                optInfo,
                masterProfile.education().stream().filter(CandidateProfileData.EducationEntry::verified).toList(),
                rankedExperience,
                rankedProjects,
                prioritizedSkills,
                achievements,
                positions,
                certs,
                "Optimized for " + job.companyName() + " - " + job.jobTitle() + " (" + effectiveTrack.getDisplayLabel() + ")."
        );

        MatchReport afterMatch = matchService.evaluate(optimizedProfile, job);

        notes.add("All retained claims are verified against Master Profile; zero unverified skills or metrics were inserted.");
        notes.add("Track selected: " + effectiveTrack.getDisplayLabel() + ".");
        if (rankedProjects.stream().anyMatch(p -> p.deploymentStatus() == CandidateProfileData.DeploymentStatus.NOT_DEPLOYED)) {
            notes.add("Verified project deployment constraint preserved: projects marked NOT_DEPLOYED remain explicitly non-deployed.");
        }

        return new OptimizationResult(
                effectiveTrack,
                masterProfile,
                optimizedProfile,
                diffs,
                beforeMatch,
                afterMatch,
                !pendingApprovals.isEmpty(),
                pendingApprovals,
                notes
        );
    }

    private String buildTrackHeadline(CandidateProfileData profile, TargetTrack track) {
        String baseEdu = profile.education().stream()
                .findFirst()
                .map(ed -> ed.degree() + (ed.fieldOfStudy() != null && !ed.fieldOfStudy().isBlank() ? " " + ed.fieldOfStudy() : ""))
                .orElse("Software Engineering Candidate");
        return switch (track) {
            case JAVA_BACKEND -> baseEdu + " | Java Backend Developer";
            case SDE -> baseEdu + " | Software Development Engineer";
            case FULL_STACK -> baseEdu + " | Full Stack Developer";
            case INTERNSHIP -> baseEdu + " | Software Engineering Intern Candidate";
        };
    }

    private int scoreSkillRelevance(String skillName, Set<String> jdKeywordsLower, TargetTrack track) {
        String norm = SkillTaxonomy.normalize(skillName).toLowerCase(Locale.ROOT);
        int score = 0;
        if (jdKeywordsLower.contains(norm)) score += 100;
        if (track == TargetTrack.JAVA_BACKEND && Set.of("java", "spring boot", "postgresql", "redis", "docker", "junit", "aws").contains(norm)) {
            score += 30;
        } else if (track == TargetTrack.FULL_STACK && Set.of("react", "javascript", "typescript", "java", "spring boot", "postgresql").contains(norm)) {
            score += 30;
        } else if (track == TargetTrack.SDE && Set.of("java", "data structures & algorithms", "object-oriented programming", "sql", "docker").contains(norm)) {
            score += 30;
        }
        return score;
    }

    private int scoreProjectRelevance(CandidateProfileData.ProjectEntry project, Set<String> jdKeywordsLower, TargetTrack track) {
        int score = 0;
        for (String tech : project.techStack()) {
            String norm = SkillTaxonomy.normalize(tech).toLowerCase(Locale.ROOT);
            if (jdKeywordsLower.contains(norm)) score += 25;
        }
        String text = (project.name() + " " + project.summary() + " " + String.join(" ", project.bullets())).toLowerCase(Locale.ROOT);
        for (String kw : jdKeywordsLower) {
            if (text.contains(kw)) score += 10;
        }
        if (track == TargetTrack.JAVA_BACKEND && text.contains("banking")) score += 20;
        if (track == TargetTrack.FULL_STACK && project.techStack().stream().anyMatch(t -> t.equalsIgnoreCase("React"))) score += 20;
        if (project.deploymentStatus() == CandidateProfileData.DeploymentStatus.NOT_DEPLOYED) {
            score -= 5; // Keep accurate, slightly rank completed projects ahead when equal
        }
        return score;
    }

    private CandidateProfileData.ProjectEntry optimizeProject(
            CandidateProfileData.ProjectEntry project,
            Set<String> jdKeywordsLower,
            TargetTrack track,
            List<OptimizationResult.SectionDiff> diffs
    ) {
        List<String> sortedStack = project.techStack().stream()
                .sorted(Comparator.comparingInt((String t) ->
                        jdKeywordsLower.contains(SkillTaxonomy.normalize(t).toLowerCase(Locale.ROOT)) ? 1 : 0).reversed())
                .toList();

        List<String> optimizedBullets = new ArrayList<>();
        for (String bullet : project.bullets()) {
            String improved = refineBulletStrictly(bullet, project);
            optimizedBullets.add(improved);
            if (!improved.equals(bullet)) {
                diffs.add(new OptimizationResult.SectionDiff(
                        "Projects",
                        project.name(),
                        bullet,
                        improved,
                        "Clarified verified technical implementation details without adding unverified claims or metrics."
                ));
            }
        }

        // Preserve exact deployment status (e.g. NOT_DEPLOYED for InternEval)
        return new CandidateProfileData.ProjectEntry(
                project.id(),
                project.name(),
                project.role(),
                sortedStack,
                project.deploymentStatus(),
                project.liveUrl(),
                project.repoUrl(),
                project.summary(),
                optimizedBullets,
                project.verified()
        );
    }

    private CandidateProfileData.ExperienceEntry optimizeExperience(
            CandidateProfileData.ExperienceEntry exp,
            Set<String> jdKeywordsLower,
            List<OptimizationResult.SectionDiff> diffs
    ) {
        List<String> improved = new ArrayList<>();
        for (String bullet : exp.bullets()) {
            String refined = refineBulletBasic(bullet);
            improved.add(refined);
            if (!refined.equals(bullet)) {
                diffs.add(new OptimizationResult.SectionDiff(
                        "Experience",
                        exp.company() + " - " + exp.role(),
                        bullet,
                        refined,
                        "Normalized bullet formatting and strong action phrasing using existing verified facts."
                ));
            }
        }
        return new CandidateProfileData.ExperienceEntry(
                exp.id(), exp.company(), exp.role(), exp.location(),
                exp.startDate(), exp.endDate(), exp.current(),
                improved, exp.techStack(), exp.verified()
        );
    }

    private String refineBulletStrictly(String bullet, CandidateProfileData.ProjectEntry project) {
        String trimmed = refineBulletBasic(bullet);
        // Ensure NOT_DEPLOYED projects never accidentally drop their in-development qualifier
        if (project.deploymentStatus() == CandidateProfileData.DeploymentStatus.NOT_DEPLOYED
                && trimmed.toLowerCase(Locale.ROOT).contains("deployed")
                && !trimmed.toLowerCase(Locale.ROOT).contains("not yet deployed")) {
            return trimmed + " (not yet deployed)";
        }
        // Surface verified tech stack cleanly if bullet doesn't mention any of the project's verified stack
        String lower = trimmed.toLowerCase(Locale.ROOT);
        boolean mentionsStack = project.techStack().stream()
                .anyMatch(t -> lower.contains(t.toLowerCase(Locale.ROOT)));
        if (!mentionsStack && !project.techStack().isEmpty()) {
            String stackHint = String.join(", ", project.techStack().stream().limit(3).toList());
            if (trimmed.endsWith(".")) {
                trimmed = trimmed.substring(0, trimmed.length() - 1) + " using " + stackHint + ".";
            } else {
                trimmed = trimmed + " using " + stackHint + ".";
            }
        }
        return trimmed;
    }

    private String refineBulletBasic(String bullet) {
        if (bullet == null) return "";
        String t = bullet.trim().replaceAll("\\s+", " ");
        if (t.isEmpty()) return t;
        t = Character.toUpperCase(t.charAt(0)) + t.substring(1);
        if (!t.endsWith(".") && !t.endsWith("!") && !t.endsWith(")")) {
            t = t + ".";
        }
        return t;
    }
}
