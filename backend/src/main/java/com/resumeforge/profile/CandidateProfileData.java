package com.resumeforge.profile;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

import java.util.ArrayList;
import java.util.List;

public record CandidateProfileData(
        @Valid PersonalInfo personalInfo,
        @Valid List<EducationEntry> education,
        @Valid List<ExperienceEntry> experience,
        @Valid List<ProjectEntry> projects,
        @Valid List<SkillEntry> skills,
        @Valid List<AchievementEntry> achievements,
        @Valid List<PositionEntry> positionsOfResponsibility,
        @Valid List<CertificationEntry> certifications,
        String rawNotes
) {
    public CandidateProfileData {
        personalInfo = personalInfo != null ? personalInfo : PersonalInfo.empty();
        education = education != null ? List.copyOf(education) : List.of();
        experience = experience != null ? List.copyOf(experience) : List.of();
        projects = projects != null ? List.copyOf(projects) : List.of();
        skills = skills != null ? List.copyOf(skills) : List.of();
        achievements = achievements != null ? List.copyOf(achievements) : List.of();
        positionsOfResponsibility = positionsOfResponsibility != null ? List.copyOf(positionsOfResponsibility) : List.of();
        certifications = certifications != null ? List.copyOf(certifications) : List.of();
    }

    public enum DeploymentStatus {
        NOT_DEPLOYED,
        LOCAL_ONLY,
        DEPLOYED,
        UNKNOWN
    }

    public record PersonalInfo(
            String fullName,
            String headline,
            String email,
            String phone,
            String location,
            String linkedinUrl,
            String githubUrl,
            String portfolioUrl,
            String leetcodeUrl
    ) {
        public static PersonalInfo empty() {
            return new PersonalInfo("", "", "", "", "", "", "", "", "");
        }
    }

    public record EducationEntry(
            String id,
            @NotBlank String institution,
            @NotBlank String degree,
            String fieldOfStudy,
            String scoreLabel,
            String scoreValue,
            String startYear,
            String graduationYear,
            List<String> coursework,
            boolean verified
    ) {
        public EducationEntry {
            coursework = coursework != null ? List.copyOf(coursework) : List.of();
        }
    }

    public record ExperienceEntry(
            String id,
            @NotBlank String company,
            @NotBlank String role,
            String location,
            String startDate,
            String endDate,
            boolean current,
            List<String> bullets,
            List<String> techStack,
            boolean verified
    ) {
        public ExperienceEntry {
            bullets = bullets != null ? List.copyOf(bullets) : List.of();
            techStack = techStack != null ? List.copyOf(techStack) : List.of();
        }
    }

    public record ProjectEntry(
            String id,
            @NotBlank String name,
            String role,
            List<String> techStack,
            DeploymentStatus deploymentStatus,
            String liveUrl,
            String repoUrl,
            String summary,
            List<String> bullets,
            boolean verified
    ) {
        public ProjectEntry {
            techStack = techStack != null ? List.copyOf(techStack) : List.of();
            deploymentStatus = deploymentStatus != null ? deploymentStatus : DeploymentStatus.UNKNOWN;
            bullets = bullets != null ? List.copyOf(bullets) : List.of();
        }
    }

    public record SkillEntry(
            String category,
            @NotBlank String name,
            boolean verified
    ) {}

    public record AchievementEntry(
            String id,
            @NotBlank String title,
            String description,
            boolean verified
    ) {}

    public record PositionEntry(
            String id,
            @NotBlank String title,
            String organization,
            String duration,
            List<String> bullets,
            boolean verified
    ) {
        public PositionEntry {
            bullets = bullets != null ? List.copyOf(bullets) : List.of();
        }
    }

    public record CertificationEntry(
            String id,
            @NotBlank String name,
            String issuer,
            String date,
            String credentialUrl,
            boolean verified
    ) {}

    public List<String> allVerifiedTokensLower() {
        List<String> tokens = new ArrayList<>();
        skills.stream().filter(SkillEntry::verified).forEach(s -> tokens.add(s.name().toLowerCase()));
        projects.stream().filter(ProjectEntry::verified).forEach(p -> {
            tokens.add(p.name().toLowerCase());
            p.techStack().forEach(t -> tokens.add(t.toLowerCase()));
        });
        experience.stream().filter(ExperienceEntry::verified).forEach(e -> {
            tokens.add(e.company().toLowerCase());
            tokens.add(e.role().toLowerCase());
            e.techStack().forEach(t -> tokens.add(t.toLowerCase()));
        });
        education.stream().filter(EducationEntry::verified).forEach(ed -> {
            tokens.add(ed.institution().toLowerCase());
            tokens.add(ed.degree().toLowerCase());
            if (ed.fieldOfStudy() != null) tokens.add(ed.fieldOfStudy().toLowerCase());
            ed.coursework().forEach(c -> tokens.add(c.toLowerCase()));
        });
        return tokens;
    }
}
