package com.resumeforge.jd;

import java.util.List;
import java.util.Map;

public record JobAnalysisResult(
        String companyName,
        String jobTitle,
        List<String> requiredSkills,
        List<String> preferredSkills,
        List<String> allTechnicalKeywords,
        Map<String, String> detectedAbbreviations,
        EducationRequirement educationRequirement,
        List<String> targetGraduationYears,
        ExperienceRequirement experienceRequirement,
        List<String> eligibilityCriteria,
        String inferredTrack
) {
    public record EducationRequirement(
            List<String> acceptedDegrees,
            List<String> acceptedBranches,
            Double minimumCgpa,
            Double minimumPercentage
    ) {}

    public record ExperienceRequirement(
            int minYears,
            int maxYears,
            boolean internshipOrFresherFriendly,
            String rawPhrase
    ) {}
}
