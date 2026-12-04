package com.resumeforge.match;

import java.util.List;
import java.util.Map;

public record MatchReport(
        double internalEstimatedScore,
        String scoreDisclaimer,
        String semanticModeUsed,
        List<ScoreComponent> components,
        List<String> matchedRequiredSkills,
        List<String> missingRequiredSkills,
        List<String> matchedPreferredSkills,
        List<String> missingPreferredSkills,
        Map<String, String> synonymMatches,
        List<EligibilityConcern> eligibilityConcerns
) {
    public static final String STANDARD_DISCLAIMER =
            "Internal heuristic estimate only. ResumeForge does not access proprietary company ATS algorithms and does not guarantee shortlisting.";

    public record ScoreComponent(
            String name,
            double weightPercent,
            double rawScorePercent,
            double weightedPoints,
            String explanation
    ) {}

    public record EligibilityConcern(
            String severity,
            String criterion,
            String detail
    ) {}
}
