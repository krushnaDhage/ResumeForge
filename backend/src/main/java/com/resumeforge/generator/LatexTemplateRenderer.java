package com.resumeforge.generator;

import com.resumeforge.profile.CandidateProfileData;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Generates a single-column, single-page A4 ATS-friendly LaTeX resume template
 * with standard headings, clean typography, clickable hyperlinks, and zero tables/photos/hidden text.
 */
@Component
public class LatexTemplateRenderer {

    public String render(CandidateProfileData profile, boolean compactMode) {
        StringBuilder tex = new StringBuilder();
        double topBottomMargin = compactMode ? 0.38 : 0.48;
        double leftRightMargin = compactMode ? 0.48 : 0.55;
        int baseFontPt = compactMode ? 9 : 10;

        tex.append("\\documentclass[a4paper,").append(baseFontPt).append("pt]{article}\n");
        tex.append("\\usepackage[T1]{fontenc}\n");
        tex.append("\\usepackage[utf8]{inputenc}\n");
        tex.append("\\usepackage{lmodern}\n");
        tex.append("\\usepackage[top=").append(topBottomMargin).append("in, bottom=").append(topBottomMargin)
                .append("in, left=").append(leftRightMargin).append("in, right=").append(leftRightMargin).append("in]{geometry}\n");
        tex.append("\\usepackage[hidelinks]{hyperref}\n");
        tex.append("\\usepackage{enumitem}\n");
        tex.append("\\usepackage{titlesec}\n");
        tex.append("\\input{glyphtounicode}\n");
        tex.append("\\pdfgentounicode=1\n");
        tex.append("\\pagestyle{empty}\n");
        tex.append("\\setlength{\\parindent}{0pt}\n");
        tex.append("\\setlength{\\parskip}{0pt}\n\n");

        tex.append("\\titleformat{\\section}{\\vspace{-4pt}\\scshape\\raggedright\\large\\bfseries}{}{0em}{}[\\color{black}\\titlerule\\vspace{-4pt}]\n");
        tex.append("\\setlist[itemize]{leftmargin=0.18in, nosep, topsep=1pt, parsep=1pt, partopsep=0pt}\n\n");

        CandidateProfileData.PersonalInfo info = profile.personalInfo();
        String safeTitle = escapeLatex(nonBlank(info.fullName(), "Candidate Resume"));
        tex.append("\\hypersetup{pdftitle={").append(safeTitle).append(" - Resume}, pdfsubject={}, pdfkeywords={}}\n\n");

        tex.append("\\begin{document}\n\n");

        // Header
        tex.append("\\begin{center}\n");
        tex.append("  {\\LARGE\\textbf{").append(escapeLatex(nonBlank(info.fullName(), "Candidate"))).append("}}\\\\[3pt]\n");
        if (info.headline() != null && !info.headline().isBlank()) {
            tex.append("  {\\small ").append(escapeLatex(info.headline())).append("}\\\\[2pt]\n");
        }
        List<String> contactItems = buildContactLatexItems(info);
        if (!contactItems.isEmpty()) {
            tex.append("  {\\small ").append(String.join(" $\\cdot$ ", contactItems)).append("}\n");
        }
        tex.append("\\end{center}\n\n");

        // Education
        if (!profile.education().isEmpty()) {
            tex.append("\\section*{EDUCATION}\n");
            for (CandidateProfileData.EducationEntry ed : profile.education()) {
                String degreePart = ed.degree()
                        + (ed.fieldOfStudy() != null && !ed.fieldOfStudy().isBlank() ? " in " + ed.fieldOfStudy() : "");
                String rightPart = ed.graduationYear() != null && !ed.graduationYear().isBlank()
                        ? "Expected " + ed.graduationYear() : "";
                tex.append("\\textbf{").append(escapeLatex(ed.institution())).append("} --- ")
                        .append(escapeLatex(degreePart));
                if (!rightPart.isBlank()) {
                    tex.append(" \\hfill ").append(escapeLatex(rightPart));
                }
                tex.append("\\\\\n");
                if (ed.scoreValue() != null && !ed.scoreValue().isBlank()) {
                    String label = ed.scoreLabel() != null && !ed.scoreLabel().isBlank() ? ed.scoreLabel() : "Score";
                    tex.append(escapeLatex(label)).append(": \\textbf{").append(escapeLatex(ed.scoreValue())).append("}");
                    if (!ed.coursework().isEmpty()) {
                        tex.append(" \\,|\\, Coursework: ").append(escapeLatex(String.join(", ", ed.coursework())));
                    }
                    tex.append("\\\\[2pt]\n");
                }
            }
            tex.append("\n");
        }

        // Technical Skills
        if (!profile.skills().isEmpty()) {
            tex.append("\\section*{TECHNICAL SKILLS}\n");
            Map<String, List<String>> grouped = new LinkedHashMap<>();
            for (CandidateProfileData.SkillEntry sk : profile.skills()) {
                String cat = sk.category() != null && !sk.category().isBlank() ? sk.category() : "Skills";
                grouped.computeIfAbsent(cat, k -> new ArrayList<>()).add(sk.name());
            }
            for (var entry : grouped.entrySet()) {
                tex.append("\\textbf{").append(escapeLatex(entry.getKey())).append(":} ")
                        .append(escapeLatex(String.join(", ", entry.getValue()))).append("\\\\[1pt]\n");
            }
            tex.append("\n");
        }

        // Experience (if present)
        if (!profile.experience().isEmpty()) {
            tex.append("\\section*{EXPERIENCE}\n");
            for (CandidateProfileData.ExperienceEntry exp : profile.experience()) {
                tex.append("\\textbf{").append(escapeLatex(exp.role())).append("} --- ")
                        .append(escapeLatex(exp.company()));
                String dates = joinNonBlank(exp.startDate(), exp.current() ? "Present" : exp.endDate(), " -- ");
                if (!dates.isBlank()) {
                    tex.append(" \\hfill ").append(escapeLatex(dates));
                }
                tex.append("\n");
                if (!exp.bullets().isEmpty()) {
                    tex.append("\\begin{itemize}\n");
                    for (String b : exp.bullets()) {
                        tex.append("  \\item ").append(escapeLatex(b)).append("\n");
                    }
                    tex.append("\\end{itemize}\n");
                }
            }
            tex.append("\n");
        }

        // Projects
        if (!profile.projects().isEmpty()) {
            tex.append("\\section*{PROJECTS}\n");
            int maxBullets = compactMode ? 2 : 3;
            for (CandidateProfileData.ProjectEntry proj : profile.projects()) {
                tex.append("\\textbf{").append(escapeLatex(proj.name())).append("}");
                if (!proj.techStack().isEmpty()) {
                    tex.append(" \\,|\\, \\textit{").append(escapeLatex(String.join(", ", proj.techStack()))).append("}");
                }
                if (proj.deploymentStatus() == CandidateProfileData.DeploymentStatus.NOT_DEPLOYED) {
                    tex.append(" \\hfill [In Development / Not Yet Deployed]");
                } else if (proj.repoUrl() != null && !proj.repoUrl().isBlank()) {
                    tex.append(" \\hfill \\href{").append(escapeUrl(proj.repoUrl())).append("}{GitHub}");
                }
                tex.append("\n");
                List<String> bullets = proj.bullets().stream().limit(maxBullets).toList();
                if (!bullets.isEmpty()) {
                    tex.append("\\begin{itemize}\n");
                    for (String b : bullets) {
                        tex.append("  \\item ").append(escapeLatex(b)).append("\n");
                    }
                    tex.append("\\end{itemize}\n");
                }
            }
            tex.append("\n");
        }

        // Achievements
        if (!profile.achievements().isEmpty()) {
            tex.append("\\section*{ACHIEVEMENTS}\n");
            tex.append("\\begin{itemize}\n");
            for (CandidateProfileData.AchievementEntry ach : profile.achievements()) {
                tex.append("  \\item ").append(escapeLatex(ach.description() != null && !ach.description().isBlank() ? ach.description() : ach.title())).append("\n");
            }
            tex.append("\\end{itemize}\n\n");
        }

        // Positions of Responsibility
        if (!profile.positionsOfResponsibility().isEmpty()) {
            tex.append("\\section*{LEADERSHIP \\& POSITIONS OF RESPONSIBILITY}\n");
            for (CandidateProfileData.PositionEntry pos : profile.positionsOfResponsibility()) {
                tex.append("\\textbf{").append(escapeLatex(pos.title())).append("}");
                if (pos.organization() != null && !pos.organization().isBlank()) {
                    tex.append(" --- ").append(escapeLatex(pos.organization()));
                }
                if (pos.duration() != null && !pos.duration().isBlank()) {
                    tex.append(" \\hfill ").append(escapeLatex(pos.duration()));
                }
                tex.append("\n");
                if (!pos.bullets().isEmpty()) {
                    tex.append("\\begin{itemize}\n");
                    for (String b : pos.bullets()) {
                        tex.append("  \\item ").append(escapeLatex(b)).append("\n");
                    }
                    tex.append("\\end{itemize}\n");
                }
            }
            tex.append("\n");
        }

        // Certifications (only if verified entries exist)
        if (!profile.certifications().isEmpty()) {
            tex.append("\\section*{CERTIFICATIONS}\n");
            tex.append("\\begin{itemize}\n");
            for (CandidateProfileData.CertificationEntry cert : profile.certifications()) {
                tex.append("  \\item ").append(escapeLatex(cert.name()));
                if (cert.issuer() != null && !cert.issuer().isBlank()) {
                    tex.append(" --- ").append(escapeLatex(cert.issuer()));
                }
                tex.append("\n");
            }
            tex.append("\\end{itemize}\n\n");
        }

        tex.append("\\end{document}\n");
        return tex.toString();
    }

    private List<String> buildContactLatexItems(CandidateProfileData.PersonalInfo info) {
        List<String> items = new ArrayList<>();
        if (hasText(info.location())) items.add(escapeLatex(info.location()));
        if (hasText(info.phone())) items.add(escapeLatex(info.phone()));
        if (hasText(info.email())) {
            items.add("\\href{mailto:" + escapeUrl(info.email()) + "}{" + escapeLatex(info.email()) + "}");
        }
        if (hasText(info.linkedinUrl())) {
            items.add("\\href{" + escapeUrl(normalizeHttp(info.linkedinUrl())) + "}{LinkedIn}");
        }
        if (hasText(info.githubUrl())) {
            items.add("\\href{" + escapeUrl(normalizeHttp(info.githubUrl())) + "}{GitHub}");
        }
        if (hasText(info.leetcodeUrl())) {
            items.add("\\href{" + escapeUrl(normalizeHttp(info.leetcodeUrl())) + "}{LeetCode}");
        }
        if (hasText(info.portfolioUrl())) {
            items.add("\\href{" + escapeUrl(normalizeHttp(info.portfolioUrl())) + "}{Portfolio}");
        }
        return items;
    }

    private String normalizeHttp(String url) {
        String u = url.trim();
        return u.startsWith("http://") || u.startsWith("https://") ? u : "https://" + u;
    }

    private boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    private String nonBlank(String s, String fallback) {
        return hasText(s) ? s.trim() : fallback;
    }

    private String joinNonBlank(String a, String b, String sep) {
        if (hasText(a) && hasText(b)) return a.trim() + sep + b.trim();
        if (hasText(a)) return a.trim();
        if (hasText(b)) return b.trim();
        return "";
    }

    public static String escapeLatex(String input) {
        if (input == null) return "";
        return input
                .replace("\\", "\\textbackslash{}")
                .replace("&", "\\&")
                .replace("%", "\\%")
                .replace("$", "\\$")
                .replace("#", "\\#")
                .replace("_", "\\_")
                .replace("{", "\\{")
                .replace("}", "\\}")
                .replace("~", "\\textasciitilde{}")
                .replace("^", "\\textasciicircum{}");
    }

    private String escapeUrl(String url) {
        return url == null ? "" : url.trim().replace("%", "\\%").replace("#", "\\#");
    }
}
