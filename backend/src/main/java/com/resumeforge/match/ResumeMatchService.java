package com.resumeforge.match;

import com.resumeforge.jd.JobAnalysisResult;
import com.resumeforge.jd.SkillTaxonomy;
import com.resumeforge.profile.CandidateProfileData;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class ResumeMatchService {

    private static final double WEIGHT_REQUIRED = 45.0;
    private static final double WEIGHT_PREFERRED = 15.0;
    private static final double WEIGHT_PROJECT_RELEVANCE = 20.0;
    private static final double WEIGHT_ELIGIBILITY_SEMANTIC = 20.0;

    private final SemanticMatchProvider semanticMatchProvider;

    public ResumeMatchService(SemanticMatchProvider semanticMatchProvider) {
        this.semanticMatchProvider = semanticMatchProvider;
    }

    public MatchReport evaluate(CandidateProfileData profile, JobAnalysisResult job) {
        Set<String> candidateNormalizedSkills = collectNormalizedCandidateSkills(profile);
        String candidateTextCorpus = buildCandidateCorpus(profile);
        Map<String, String> synonymMatches = new LinkedHashMap<>();

        // 1. Required skills
        List<String> matchedRequired = new ArrayList<>();
        List<String> missingRequired = new ArrayList<>();
        for (String req : job.requiredSkills()) {
            String canonical = SkillTaxonomy.normalize(req);
            if (isSkillPresent(canonical, candidateNormalizedSkills, candidateTextCorpus, synonymMatches)) {
                matchedRequired.add(canonical);
            } else {
                missingRequired.add(canonical);
            }
        }

        double reqScorePct = job.requiredSkills().isEmpty()
                ? 85.0
                : (matchedRequired.size() * 100.0) / job.requiredSkills().size();

        // 2. Preferred skills
        List<String> matchedPreferred = new ArrayList<>();
        List<String> missingPreferred = new ArrayList<>();
        for (String pref : job.preferredSkills()) {
            String canonical = SkillTaxonomy.normalize(pref);
            if (isSkillPresent(canonical, candidateNormalizedSkills, candidateTextCorpus, synonymMatches)) {
                matchedPreferred.add(canonical);
            } else {
                missingPreferred.add(canonical);
            }
        }

        double prefScorePct = job.preferredSkills().isEmpty()
                ? 100.0
                : (matchedPreferred.size() * 100.0) / job.preferredSkills().size();

        // 3. Project & Experience Evidence Relevance
        double projectRelevancePct = computeProjectEvidenceScore(profile, job);

        // 4. Eligibility + Semantic Alignment
        List<MatchReport.EligibilityConcern> concerns = evaluateEligibility(profile, job);
        SemanticMatchProvider.SemanticScore semantic = semanticMatchProvider.computeSemanticAlignment(profile, job);
        double eligibilityPenalty = concerns.stream()
                .mapToDouble(c -> "HIGH".equals(c.severity()) ? 35.0 : "MEDIUM".equals(c.severity()) ? 15.0 : 5.0)
                .sum();
        double eligibilityBase = Math.max(0.0, 100.0 - eligibilityPenalty);
        double combinedEligSemanticPct = Math.round((0.5 * eligibilityBase + 0.5 * semantic.scorePercent()) * 10.0) / 10.0;

        double wReq = round1(reqScorePct * WEIGHT_REQUIRED / 100.0);
        double wPref = round1(prefScorePct * WEIGHT_PREFERRED / 100.0);
        double wProj = round1(projectRelevancePct * WEIGHT_PROJECT_RELEVANCE / 100.0);
        double wElig = round1(combinedEligSemanticPct * WEIGHT_ELIGIBILITY_SEMANTIC / 100.0);

        double total = round1(Math.min(100.0, wReq + wPref + wProj + wElig));

        List<MatchReport.ScoreComponent> components = List.of(
                new MatchReport.ScoreComponent(
                        "Required Skills Match",
                        WEIGHT_REQUIRED,
                        round1(reqScorePct),
                        wReq,
                        job.requiredSkills().isEmpty()
                                ? "No explicit required skills detected; default baseline 85.0%."
                                : String.format("%d of %d required skills matched in verified profile.", matchedRequired.size(), job.requiredSkills().size())
                ),
                new MatchReport.ScoreComponent(
                        "Preferred Skills Match",
                        WEIGHT_PREFERRED,
                        round1(prefScorePct),
                        wPref,
                        job.preferredSkills().isEmpty()
                                ? "No separate preferred skills listed in JD; full weight awarded."
                                : String.format("%d of %d preferred skills matched.", matchedPreferred.size(), job.preferredSkills().size())
                ),
                new MatchReport.ScoreComponent(
                        "Verified Project & Bullet Evidence",
                        WEIGHT_PROJECT_RELEVANCE,
                        round1(projectRelevancePct),
                        wProj,
                        "Measures how many JD keywords are backed by concrete verified project descriptions, tech stacks, or experience bullets."
                ),
                new MatchReport.ScoreComponent(
                        "Eligibility & Semantic Alignment",
                        WEIGHT_ELIGIBILITY_SEMANTIC,
                        combinedEligSemanticPct,
                        wElig,
                        String.format("Eligibility score %.1f%% combined with %s (%.1f%%). %s",
                                eligibilityBase, semantic.modeName(), semantic.scorePercent(), semantic.explanation())
                )
        );

        return new MatchReport(
                total,
                MatchReport.STANDARD_DISCLAIMER,
                semantic.modeName(),
                components,
                matchedRequired,
                missingRequired,
                matchedPreferred,
                missingPreferred,
                synonymMatches,
                concerns
        );
    }

    private Set<String> collectNormalizedCandidateSkills(CandidateProfileData profile) {
        Set<String> set = new LinkedHashSet<>();
        profile.skills().stream()
                .filter(CandidateProfileData.SkillEntry::verified)
                .forEach(s -> set.add(SkillTaxonomy.normalize(s.name()).toLowerCase(Locale.ROOT)));
        profile.projects().stream()
                .filter(CandidateProfileData.ProjectEntry::verified)
                .forEach(p -> p.techStack().forEach(t -> set.add(SkillTaxonomy.normalize(t).toLowerCase(Locale.ROOT))));
        profile.experience().stream()
                .filter(CandidateProfileData.ExperienceEntry::verified)
                .forEach(e -> e.techStack().forEach(t -> set.add(SkillTaxonomy.normalize(t).toLowerCase(Locale.ROOT))));
        return set;
    }

    private String buildCandidateCorpus(CandidateProfileData profile) {
        StringBuilder sb = new StringBuilder();
        profile.education().forEach(ed -> {
            sb.append(ed.institution()).append(' ').append(ed.degree()).append(' ').append(ed.fieldOfStudy()).append(' ');
            ed.coursework().forEach(c -> sb.append(c).append(' '));
        });
        profile.projects().forEach(p -> {
            sb.append(p.name()).append(' ').append(p.summary()).append(' ');
            p.techStack().forEach(t -> sb.append(t).append(' '));
            p.bullets().forEach(b -> sb.append(b).append(' '));
        });
        profile.experience().forEach(e -> {
            sb.append(e.company()).append(' ').append(e.role()).append(' ');
            e.bullets().forEach(b -> sb.append(b).append(' '));
        });
        profile.achievements().forEach(a -> sb.append(a.title()).append(' ').append(a.description()).append(' '));
        return sb.toString().toLowerCase(Locale.ROOT);
    }

    private boolean isSkillPresent(
            String canonicalSkill,
            Set<String> candidateNormalizedSkills,
            String corpusLower,
            Map<String, String> synonymMatches
    ) {
        if (candidateNormalizedSkills.contains(canonicalSkill.toLowerCase(Locale.ROOT))) {
            return true;
        }
        for (String alias : SkillTaxonomy.equivalentsFor(canonicalSkill)) {
            Pattern p = Pattern.compile("(?<![a-z0-9_])" + Pattern.quote(alias) + "(?![a-z0-9_])");
            if (p.matcher(corpusLower).find()) {
                if (!alias.equalsIgnoreCase(canonicalSkill)) {
                    synonymMatches.putIfAbsent(alias, canonicalSkill);
                }
                return true;
            }
        }
        return false;
    }

    private double computeProjectEvidenceScore(CandidateProfileData profile, JobAnalysisResult job) {
        if (job.allTechnicalKeywords().isEmpty()) return 80.0;
        StringBuilder evidence = new StringBuilder();
        profile.projects().stream().filter(CandidateProfileData.ProjectEntry::verified).forEach(p -> {
            evidence.append(p.name()).append(' ').append(p.summary()).append(' ');
            p.techStack().forEach(t -> evidence.append(t).append(' '));
            p.bullets().forEach(b -> evidence.append(b).append(' '));
        });
        profile.experience().stream().filter(CandidateProfileData.ExperienceEntry::verified).forEach(e -> {
            e.techStack().forEach(t -> evidence.append(t).append(' '));
            e.bullets().forEach(b -> evidence.append(b).append(' '));
        });
        profile.achievements().stream().filter(CandidateProfileData.AchievementEntry::verified)
                .forEach(a -> evidence.append(a.title()).append(' ').append(a.description()).append(' '));

        String lower = evidence.toString().toLowerCase(Locale.ROOT);
        int hits = 0;
        for (String kw : job.allTechnicalKeywords()) {
            for (String alias : SkillTaxonomy.equivalentsFor(kw)) {
                if (lower.contains(alias)) {
                    hits++;
                    break;
                }
            }
        }
        return round1(Math.min(100.0, (hits * 100.0) / job.allTechnicalKeywords().size()));
    }

    private List<MatchReport.EligibilityConcern> evaluateEligibility(CandidateProfileData profile, JobAnalysisResult job) {
        List<MatchReport.EligibilityConcern> concerns = new ArrayList<>();

        // Graduation year check
        List<String> candidateGradYears = profile.education().stream()
                .map(CandidateProfileData.EducationEntry::graduationYear)
                .filter(y -> y != null && !y.isBlank())
                .toList();

        if (!job.targetGraduationYears().isEmpty() && !candidateGradYears.isEmpty()) {
            boolean matchesAny = candidateGradYears.stream().anyMatch(job.targetGraduationYears()::contains);
            if (!matchesAny) {
                concerns.add(new MatchReport.EligibilityConcern(
                        "HIGH",
                        "Graduation Year",
                        "JD targets batch " + String.join("/", job.targetGraduationYears())
                                + ", whereas verified profile lists expected graduation " + String.join("/", candidateGradYears) + "."
                ));
            }
        }

        // Minimum CGPA check
        if (job.educationRequirement() != null && job.educationRequirement().minimumCgpa() != null) {
            double reqCgpa = job.educationRequirement().minimumCgpa();
            Optional<Double> candidateCgpa = extractCandidateCgpa(profile);
            if (candidateCgpa.isPresent() && candidateCgpa.get() < reqCgpa) {
                concerns.add(new MatchReport.EligibilityConcern(
                        "HIGH",
                        "Minimum CGPA",
                        String.format("JD requires CGPA %.2f, candidate profile has %.2f.", reqCgpa, candidateCgpa.get())
                ));
            }
        }

        // Experience years check
        if (job.experienceRequirement() != null && job.experienceRequirement().minYears() >= 2 && profile.experience().isEmpty()) {
            concerns.add(new MatchReport.EligibilityConcern(
                    "HIGH",
                    "Experience Requirement",
                    "JD specifies " + job.experienceRequirement().rawPhrase()
                            + ", while candidate profile reflects student/internship/project experience."
            ));
        } else if (job.experienceRequirement() != null && job.experienceRequirement().minYears() == 1 && profile.experience().isEmpty()) {
            concerns.add(new MatchReport.EligibilityConcern(
                    "MEDIUM",
                    "Experience Requirement",
                    "JD asks for " + job.experienceRequirement().rawPhrase()
                            + "; strong verified projects can partially offset, but check entry-level flexibility."
            ));
        }

        return concerns;
    }

    private Optional<Double> extractCandidateCgpa(CandidateProfileData profile) {
        Pattern p = Pattern.compile("(\\d+(?:\\.\\d+)?)");
        for (CandidateProfileData.EducationEntry ed : profile.education()) {
            if (ed.scoreLabel() != null && ed.scoreLabel().toUpperCase(Locale.ROOT).contains("CGPA")
                    && ed.scoreValue() != null) {
                Matcher m = p.matcher(ed.scoreValue());
                if (m.find()) {
                    return Optional.of(Double.parseDouble(m.group(1)));
                }
            }
        }
        return Optional.empty();
    }

    private double round1(double val) {
        return Math.round(val * 10.0) / 10.0;
    }
}
