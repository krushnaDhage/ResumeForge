package com.resumeforge.profile;

import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Provides a strictly verified baseline profile containing ONLY explicit facts provided by the candidate.
 * Never fabricates metrics, certifications, deployment status, experience, or contact details.
 */
@Component
public class VerifiedProfileSeeder {

    public CandidateProfileData buildVerifiedBaseline() {
        CandidateProfileData.PersonalInfo personalInfo = new CandidateProfileData.PersonalInfo(
                "Candidate (Import Master Resume or Edit Name)",
                "B.Tech Information Technology Student | Java Backend & SDE Aspirant",
                "",
                "",
                "Sangli, Maharashtra, India",
                "",
                "",
                "",
                ""
        );

        List<CandidateProfileData.EducationEntry> education = List.of(
                new CandidateProfileData.EducationEntry(
                        "edu-btech",
                        "WCE Sangli",
                        "B.Tech",
                        "Information Technology",
                        "CGPA",
                        "9.00/10",
                        "",
                        "2028",
                        List.of("Data Structures & Algorithms", "Object-Oriented Programming", "Database Management Systems"),
                        true
                ),
                new CandidateProfileData.EducationEntry(
                        "edu-diploma",
                        "Diploma",
                        "Diploma",
                        "Information Technology / Engineering",
                        "Percentage",
                        "95.20%",
                        "",
                        "",
                        List.of(),
                        true
                )
        );

        List<CandidateProfileData.ProjectEntry> projects = List.of(
                new CandidateProfileData.ProjectEntry(
                        "proj-banking",
                        "Online Banking and Fraud Detection System",
                        "Self-Developed",
                        List.of("Java", "Spring Boot", "PostgreSQL", "Docker", "JUnit"),
                        CandidateProfileData.DeploymentStatus.LOCAL_ONLY,
                        "",
                        "",
                        "Self-developed online banking backend with transaction processing and fraud detection workflows.",
                        List.of(
                                "Designed and built a self-developed Online Banking and Fraud Detection System using Java.",
                                "Implemented core banking transaction flows and rule-based fraud detection checks with JUnit verification."
                        ),
                        true
                ),
                new CandidateProfileData.ProjectEntry(
                        "proj-mcdm",
                        "Universal MCDM Platform",
                        "Developer",
                        List.of("Java", "Spring Boot", "React", "Docker"),
                        CandidateProfileData.DeploymentStatus.LOCAL_ONLY,
                        "",
                        "",
                        "Completed Multi-Criteria Decision Making (MCDM) platform supporting 19 decision analysis methods.",
                        List.of(
                                "Completed Universal MCDM Platform supporting 19 multi-criteria decision making methods.",
                                "Structured modular calculation pipelines enabling unified comparison across 19 supported MCDM algorithms."
                        ),
                        true
                ),
                new CandidateProfileData.ProjectEntry(
                        "proj-interneval",
                        "InternEval",
                        "Internship Project",
                        List.of("Java", "Spring Boot", "PostgreSQL", "Redis"),
                        CandidateProfileData.DeploymentStatus.NOT_DEPLOYED,
                        "",
                        "",
                        "Internship evaluation project (currently in development / not yet deployed).",
                        List.of(
                                "Developing InternEval internship evaluation workflows (project currently not yet deployed).",
                                "Structured backend domain entities and evaluation workflow components."
                        ),
                        true
                )
        );

        List<CandidateProfileData.SkillEntry> skills = List.of(
                new CandidateProfileData.SkillEntry("Languages", "Java", true),
                new CandidateProfileData.SkillEntry("Frameworks & Backend", "Spring Boot", true),
                new CandidateProfileData.SkillEntry("Databases & Caching", "PostgreSQL", true),
                new CandidateProfileData.SkillEntry("Databases & Caching", "Redis", true),
                new CandidateProfileData.SkillEntry("DevOps & Cloud", "Docker", true),
                new CandidateProfileData.SkillEntry("DevOps & Cloud", "AWS", true),
                new CandidateProfileData.SkillEntry("Testing", "JUnit", true)
        );

        List<CandidateProfileData.AchievementEntry> achievements = List.of(
                new CandidateProfileData.AchievementEntry(
                        "ach-leetcode",
                        "Solved 350+ LeetCode problems",
                        "Solved 350+ LeetCode problems across data structures and algorithms.",
                        true
                )
        );

        List<CandidateProfileData.PositionEntry> positions = List.of(
                new CandidateProfileData.PositionEntry(
                        "pos-sait",
                        "SAIT Secretary",
                        "SAIT (WCE Sangli)",
                        "",
                        List.of("Serving as SAIT Secretary, coordinating student technical and departmental activities."),
                        true
                )
        );

        return new CandidateProfileData(
                personalInfo,
                education,
                List.of(),
                projects,
                skills,
                achievements,
                positions,
                List.of(),
                "Verified baseline seeded from explicit candidate facts. Import your PDF/DOCX master resume to merge full details."
        );
    }
}
