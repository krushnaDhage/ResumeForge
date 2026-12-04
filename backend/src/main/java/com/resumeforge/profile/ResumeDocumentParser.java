package com.resumeforge.profile;

import com.resumeforge.exception.InvalidResumeFileException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.tika.Tika;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Extracts text and structured candidate profile data from PDF and DOCX resumes
 * using Apache Tika (MIME detection), Apache PDFBox, and Apache POI.
 */
@Component
public class ResumeDocumentParser {

    private static final Pattern EMAIL_PATTERN = Pattern.compile("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}");
    private static final Pattern PHONE_PATTERN = Pattern.compile("(?:\\+?\\d{1,3}[\\s-]?)?(?:\\(?\\d{3,5}\\)?[\\s-]?)?\\d{3,5}[\\s-]?\\d{4,5}");
    private static final Pattern URL_PATTERN = Pattern.compile("https?://[^\\s),;]+|(?:www\\.|github\\.com/|linkedin\\.com/in/|leetcode\\.com/(?:u/)?)[^\\s),;]+", Pattern.CASE_INSENSITIVE);
    private static final Pattern CGPA_PATTERN = Pattern.compile("(?:CGPA|GPA)\\s*[:\\-]?\\s*(\\d+(?:\\.\\d+)?(?:\\s*/\\s*\\d+(?:\\.\\d+)?)?)", Pattern.CASE_INSENSITIVE);
    private static final Pattern PERCENT_PATTERN = Pattern.compile("(\\d{2,3}(?:\\.\\d{1,2})?%)");
    private static final Pattern YEAR_PATTERN = Pattern.compile("\\b(20\\d{2})\\b");

    private final Tika tika = new Tika();

    public ParsedResumeResult parse(byte[] bytes, String filename) {
        if (bytes == null || bytes.length == 0) {
            throw new InvalidResumeFileException("Uploaded file is empty.");
        }

        String detectedMime = tika.detect(bytes, filename);
        String lowerName = filename != null ? filename.toLowerCase(Locale.ROOT) : "";

        String extractedText;
        if ("application/pdf".equalsIgnoreCase(detectedMime) || lowerName.endsWith(".pdf")) {
            extractedText = extractPdfText(bytes);
        } else if (isDocxMime(detectedMime) || lowerName.endsWith(".docx")) {
            extractedText = extractDocxText(bytes);
        } else {
            throw new InvalidResumeFileException(
                    "Unsupported file type (" + detectedMime + "). Only PDF and DOCX resumes are supported."
            );
        }

        if (extractedText == null || extractedText.isBlank()) {
            throw new InvalidResumeFileException(
                    "No extractable text was found in the uploaded file. Scanned image-only PDFs are not ATS-readable."
            );
        }

        CandidateProfileData structured = structureText(extractedText);
        return new ParsedResumeResult(detectedMime, extractedText, structured);
    }

    private boolean isDocxMime(String mime) {
        return "application/vnd.openxmlformats-officedocument.wordprocessingml.document".equalsIgnoreCase(mime)
                || "application/x-tika-ooxml".equalsIgnoreCase(mime)
                || "application/zip".equalsIgnoreCase(mime);
    }

    private String extractPdfText(byte[] bytes) {
        try (PDDocument doc = Loader.loadPDF(bytes)) {
            if (doc.isEncrypted()) {
                throw new InvalidResumeFileException("PDF is encrypted or password-protected and cannot be parsed.");
            }
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            return normalizeText(stripper.getText(doc));
        } catch (InvalidResumeFileException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new InvalidResumeFileException("Malformed or unreadable PDF file: " + ex.getMessage(), ex);
        }
    }

    private String extractDocxText(byte[] bytes) {
        try (XWPFDocument doc = new XWPFDocument(new ByteArrayInputStream(bytes));
             XWPFWordExtractor extractor = new XWPFWordExtractor(doc)) {
            return normalizeText(extractor.getText());
        } catch (Exception ex) {
            throw new InvalidResumeFileException("Malformed or unreadable DOCX file: " + ex.getMessage(), ex);
        }
    }

    private String normalizeText(String raw) {
        if (raw == null) return "";
        return raw.replace("\r\n", "\n")
                .replace('\r', '\n')
                .replaceAll("[ \\t]+", " ")
                .replaceAll("\\n{3,}", "\n\n")
                .trim();
    }

    public CandidateProfileData structureText(String text) {
        List<String> lines = Arrays.stream(text.split("\\n"))
                .map(String::trim)
                .filter(l -> !l.isEmpty())
                .toList();

        String fullName = "";
        for (String line : lines) {
            if (!line.contains("@") && !line.toLowerCase(Locale.ROOT).contains("http")
                    && !isSectionHeader(line) && line.length() <= 60) {
                fullName = line;
                break;
            }
        }

        String email = firstMatch(EMAIL_PATTERN, text);
        String phone = extractPhone(text);
        String linkedin = "";
        String github = "";
        String leetcode = "";
        String portfolio = "";

        Matcher urlMatcher = URL_PATTERN.matcher(text);
        while (urlMatcher.find()) {
            String url = urlMatcher.group();
            String normalized = url.startsWith("http") ? url : "https://" + url;
            String lower = normalized.toLowerCase(Locale.ROOT);
            if (lower.contains("linkedin.com") && linkedin.isEmpty()) {
                linkedin = normalized;
            } else if (lower.contains("github.com") && github.isEmpty()) {
                github = normalized;
            } else if (lower.contains("leetcode.com") && leetcode.isEmpty()) {
                leetcode = normalized;
            } else if (portfolio.isEmpty() && !lower.contains("linkedin.com") && !lower.contains("github.com")) {
                portfolio = normalized;
            }
        }

        Map<String, List<String>> sections = splitSections(lines);

        List<CandidateProfileData.EducationEntry> education = parseEducation(sections.getOrDefault("EDUCATION", List.of()));
        List<CandidateProfileData.ExperienceEntry> experience = parseExperience(sections.getOrDefault("EXPERIENCE", List.of()));
        List<CandidateProfileData.ProjectEntry> projects = parseProjects(sections.getOrDefault("PROJECTS", List.of()));
        List<CandidateProfileData.SkillEntry> skills = parseSkills(sections.getOrDefault("SKILLS", List.of()));
        List<CandidateProfileData.AchievementEntry> achievements = parseAchievements(sections.getOrDefault("ACHIEVEMENTS", List.of()));
        List<CandidateProfileData.PositionEntry> positions = parsePositions(sections.getOrDefault("LEADERSHIP", List.of()));
        List<CandidateProfileData.CertificationEntry> certs = parseCertifications(sections.getOrDefault("CERTIFICATIONS", List.of()));

        return new CandidateProfileData(
                new CandidateProfileData.PersonalInfo(fullName, "", email, phone, "", linkedin, github, portfolio, leetcode),
                education,
                experience,
                projects,
                skills,
                achievements,
                positions,
                certs,
                "Imported from source document; verify all extracted entries before generating resumes."
        );
    }

    private Map<String, List<String>> splitSections(List<String> lines) {
        Map<String, List<String>> map = new LinkedHashMap<>();
        String current = "HEADER";
        for (String line : lines) {
            String detected = detectSection(line);
            if (detected != null) {
                current = detected;
                map.putIfAbsent(current, new ArrayList<>());
            } else {
                map.computeIfAbsent(current, k -> new ArrayList<>()).add(line);
            }
        }
        return map;
    }

    private boolean isSectionHeader(String line) {
        return detectSection(line) != null;
    }

    private String detectSection(String line) {
        String clean = line.replaceAll("[:|\\-_]", " ").trim().toUpperCase(Locale.ROOT);
        if (clean.length() > 45) return null;
        if (clean.matches("^(EDUCATION|ACADEMIC BACKGROUND|QUALIFICATIONS)$")) return "EDUCATION";
        if (clean.matches("^(EXPERIENCE|WORK EXPERIENCE|INTERNSHIPS?|EMPLOYMENT)$")) return "EXPERIENCE";
        if (clean.matches("^(PROJECTS|ACADEMIC PROJECTS|PERSONAL PROJECTS|KEY PROJECTS)$")) return "PROJECTS";
        if (clean.matches("^(SKILLS|TECHNICAL SKILLS|CORE COMPETENCIES|TECHNOLOGIES)$")) return "SKILLS";
        if (clean.matches("^(ACHIEVEMENTS|HONORS|AWARDS|COMPETITIVE PROGRAMMING)$")) return "ACHIEVEMENTS";
        if (clean.matches("^(POSITIONS OF RESPONSIBILITY|LEADERSHIP|ACTIVITIES|EXTRACURRICULAR.*)$")) return "LEADERSHIP";
        if (clean.matches("^(CERTIFICATIONS?|LICENSES)$")) return "CERTIFICATIONS";
        return null;
    }

    private List<CandidateProfileData.EducationEntry> parseEducation(List<String> lines) {
        if (lines.isEmpty()) return List.of();
        List<CandidateProfileData.EducationEntry> entries = new ArrayList<>();
        StringBuilder block = new StringBuilder();
        int idx = 1;
        for (String line : lines) {
            if (!block.isEmpty() && (line.contains("B.Tech") || line.contains("Diploma") || line.contains("University")
                    || line.contains("College") || line.contains("Institute"))) {
                entries.add(buildEducation(idx++, block.toString()));
                block.setLength(0);
            }
            if (!block.isEmpty()) block.append(" | ");
            block.append(line);
        }
        if (!block.isEmpty()) {
            entries.add(buildEducation(idx, block.toString()));
        }
        return entries;
    }

    private CandidateProfileData.EducationEntry buildEducation(int idx, String text) {
        String scoreLabel = "";
        String scoreValue = "";
        Matcher cgpa = CGPA_PATTERN.matcher(text);
        if (cgpa.find()) {
            scoreLabel = "CGPA";
            scoreValue = cgpa.group(1).replaceAll("\\s+", "");
        } else {
            Matcher pct = PERCENT_PATTERN.matcher(text);
            if (pct.find()) {
                scoreLabel = "Percentage";
                scoreValue = pct.group(1);
            }
        }
        String gradYear = "";
        Matcher yr = YEAR_PATTERN.matcher(text);
        while (yr.find()) {
            gradYear = yr.group(1);
        }
        String[] parts = text.split("\\s*\\|\\s*");
        String institution = parts[0].trim();
        String degree = parts.length > 1 ? parts[1].trim() : text;
        return new CandidateProfileData.EducationEntry(
                "edu-" + idx, institution, degree, "", scoreLabel, scoreValue, "", gradYear, List.of(), true
        );
    }

    private List<CandidateProfileData.ExperienceEntry> parseExperience(List<String> lines) {
        if (lines.isEmpty()) return List.of();
        List<CandidateProfileData.ExperienceEntry> list = new ArrayList<>();
        String currentTitle = null;
        List<String> bullets = new ArrayList<>();
        int idx = 1;
        for (String line : lines) {
            if (isBullet(line)) {
                bullets.add(stripBullet(line));
            } else {
                if (currentTitle != null) {
                    list.add(new CandidateProfileData.ExperienceEntry(
                            "exp-" + idx++, currentTitle, currentTitle, "", "", "", false, bullets, List.of(), true
                    ));
                    bullets = new ArrayList<>();
                }
                currentTitle = line;
            }
        }
        if (currentTitle != null) {
            list.add(new CandidateProfileData.ExperienceEntry(
                    "exp-" + idx, currentTitle, currentTitle, "", "", "", false, bullets, List.of(), true
            ));
        }
        return list;
    }

    private List<CandidateProfileData.ProjectEntry> parseProjects(List<String> lines) {
        if (lines.isEmpty()) return List.of();
        List<CandidateProfileData.ProjectEntry> list = new ArrayList<>();
        String currentName = null;
        List<String> bullets = new ArrayList<>();
        int idx = 1;
        for (String line : lines) {
            if (isBullet(line)) {
                bullets.add(stripBullet(line));
            } else {
                if (currentName != null) {
                    list.add(buildProject(idx++, currentName, bullets));
                    bullets = new ArrayList<>();
                }
                currentName = line;
            }
        }
        if (currentName != null) {
            list.add(buildProject(idx, currentName, bullets));
        }
        return list;
    }

    private CandidateProfileData.ProjectEntry buildProject(int idx, String header, List<String> bullets) {
        String name = header;
        List<String> stack = new ArrayList<>();
        int sep = header.indexOf('|');
        if (sep > 0) {
            name = header.substring(0, sep).trim();
            String rest = header.substring(sep + 1);
            for (String token : rest.split("[,/]")) {
                String t = token.trim();
                if (!t.isEmpty()) stack.add(t);
            }
        }
        return new CandidateProfileData.ProjectEntry(
                "proj-" + idx,
                name,
                "",
                stack,
                CandidateProfileData.DeploymentStatus.UNKNOWN,
                "",
                "",
                "",
                bullets,
                true
        );
    }

    private List<CandidateProfileData.SkillEntry> parseSkills(List<String> lines) {
        List<CandidateProfileData.SkillEntry> skills = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String line : lines) {
            String category = "Technical";
            String content = line;
            int colon = line.indexOf(':');
            if (colon > 0 && colon < 32) {
                category = line.substring(0, colon).trim();
                content = line.substring(colon + 1);
            }
            for (String raw : content.split("[,;|•]")) {
                String s = raw.trim();
                if (!s.isEmpty() && s.length() <= 45 && seen.add(s.toLowerCase(Locale.ROOT))) {
                    skills.add(new CandidateProfileData.SkillEntry(category, s, true));
                }
            }
        }
        return skills;
    }

    private List<CandidateProfileData.AchievementEntry> parseAchievements(List<String> lines) {
        List<CandidateProfileData.AchievementEntry> list = new ArrayList<>();
        int idx = 1;
        for (String line : lines) {
            String clean = stripBullet(line);
            if (!clean.isEmpty()) {
                list.add(new CandidateProfileData.AchievementEntry("ach-" + idx++, clean, clean, true));
            }
        }
        return list;
    }

    private List<CandidateProfileData.PositionEntry> parsePositions(List<String> lines) {
        List<CandidateProfileData.PositionEntry> list = new ArrayList<>();
        int idx = 1;
        for (String line : lines) {
            String clean = stripBullet(line);
            if (!clean.isEmpty()) {
                list.add(new CandidateProfileData.PositionEntry("pos-" + idx++, clean, "", "", List.of(), true));
            }
        }
        return list;
    }

    private List<CandidateProfileData.CertificationEntry> parseCertifications(List<String> lines) {
        List<CandidateProfileData.CertificationEntry> list = new ArrayList<>();
        int idx = 1;
        for (String line : lines) {
            String clean = stripBullet(line);
            if (!clean.isEmpty()) {
                list.add(new CandidateProfileData.CertificationEntry("cert-" + idx++, clean, "", "", "", true));
            }
        }
        return list;
    }

    private boolean isBullet(String line) {
        return line.startsWith("-") || line.startsWith("•") || line.startsWith("*") || line.startsWith("–");
    }

    private String stripBullet(String line) {
        return line.replaceFirst("^[\\-•*–]+\\s*", "").trim();
    }

    private String firstMatch(Pattern pattern, String text) {
        Matcher m = pattern.matcher(text);
        return m.find() ? m.group() : "";
    }

    private String extractPhone(String text) {
        Matcher m = PHONE_PATTERN.matcher(text);
        while (m.find()) {
            String digits = m.group().replaceAll("\\D", "");
            if (digits.length() >= 10 && digits.length() <= 13) {
                return m.group().trim();
            }
        }
        return "";
    }

    public record ParsedResumeResult(String mimeType, String extractedText, CandidateProfileData profileData) {}
}
