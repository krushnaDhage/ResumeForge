package com.resumeforge.skillgap;

import java.util.List;

public record SkillGapReport(
        String companyName,
        String jobTitle,
        List<LearningPriority> learningPriorities,
        List<ProjectImprovementSuggestion> projectSuggestions,
        String integrityNotice
) {
    public record LearningPriority(
            String skill,
            String category,
            String priority,
            String rationale,
            String suggestedAction
    ) {}

    public record ProjectImprovementSuggestion(
            String projectName,
            String currentDeploymentStatus,
            String targetSkillToDemonstrate,
            String suggestion
    ) {}
}
