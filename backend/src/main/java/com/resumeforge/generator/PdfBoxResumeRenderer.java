package com.resumeforge.generator;

import com.resumeforge.profile.CandidateProfileData;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.interactive.action.PDActionURI;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDBorderStyleDictionary;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.*;

/**
 * Deterministic single-column A4 ATS-friendly PDF renderer built on Apache PDFBox.
 * Embeds TrueType fonts with ToUnicode CMap when available on the host OS, preserves linear
 * top-to-bottom reading order, attaches valid clickable URI link annotations, and detects page overflow.
 */
@Component
public class PdfBoxResumeRenderer {

    private static final float MARGIN_X = 40f;
    private static final float TOP_MARGIN = 36f;
    private static final float BOTTOM_MARGIN = 34f;
    private static final Color TEXT_DARK = new Color(24, 24, 27);
    private static final Color TEXT_MUTED = new Color(63, 63, 70);
    private static final Color LINK_BLUE = new Color(29, 78, 216);
    private static final Color RULE_GRAY = new Color(180, 184, 192);

    private static final List<String> REGULAR_FONT_PATHS = List.of(
            "C:\\Windows\\Fonts\\arial.ttf",
            "C:\\Windows\\Fonts\\calibri.ttf",
            "/usr/share/fonts/truetype/liberation/LiberationSans-Regular.ttf",
            "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"
    );

    private static final List<String> BOLD_FONT_PATHS = List.of(
            "C:\\Windows\\Fonts\\arialbd.ttf",
            "C:\\Windows\\Fonts\\calibrib.ttf",
            "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf",
            "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
    );

    private static final List<String> ITALIC_FONT_PATHS = List.of(
            "C:\\Windows\\Fonts\\ariali.ttf",
            "C:\\Windows\\Fonts\\calibrii.ttf",
            "/usr/share/fonts/truetype/liberation/LiberationSans-Italic.ttf",
            "/usr/share/fonts/truetype/dejavu/DejaVuSans-Oblique.ttf"
    );

    public RenderOutcome renderSinglePageA4(CandidateProfileData profile) {
        // First pass at standard spacing; if overflow occurs, automatically compact spacing & secondary bullets
        try {
            RenderAttempt standard = renderInternal(profile, false);
            if (!standard.overflowed()) {
                return new RenderOutcome(standard.pdfBytes(), 1, false, false);
            }
            RenderAttempt compacted = renderInternal(profile, true);
            return new RenderOutcome(compacted.pdfBytes(), compacted.pageCount(), compacted.overflowed(), true);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to generate ATS PDF via PDFBox: " + ex.getMessage(), ex);
        }
    }

    private RenderAttempt renderInternal(CandidateProfileData profile, boolean compact) throws IOException {
        try (PDDocument doc = new PDDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            FontBundle fonts = loadFonts(doc);
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);

            float pageWidth = page.getMediaBox().getWidth();
            float pageHeight = page.getMediaBox().getHeight();
            float contentWidth = pageWidth - 2 * MARGIN_X;
            float y = pageHeight - TOP_MARGIN;
            float bodyFontSize = compact ? 9.2f : 9.8f;
            float leading = compact ? 12.2f : 13.5f;
            boolean overflowed = false;

            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                CandidateProfileData.PersonalInfo info = profile.personalInfo();

                // Header Name
                String fullName = hasText(info.fullName()) ? info.fullName().trim() : "Candidate Resume";
                y = drawCenteredText(cs, fonts.bold(), 16.5f, fullName, pageWidth, y, TEXT_DARK);
                y -= 4f;

                if (hasText(info.headline())) {
                    y = drawCenteredText(cs, fonts.regular(), 9.5f, info.headline().trim(), pageWidth, y, TEXT_MUTED);
                    y -= 3f;
                }

                // Contact line with clickable links
                y = drawContactRow(cs, page, fonts.regular(), 8.8f, info, pageWidth, y);
                y -= (compact ? 7f : 10f);

                // Education
                if (!profile.education().isEmpty()) {
                    y = drawSectionHeader(cs, fonts.bold(), "EDUCATION", MARGIN_X, contentWidth, y);
                    for (CandidateProfileData.EducationEntry ed : profile.education()) {
                        if (y < BOTTOM_MARGIN + 20f) { overflowed = true; break; }
                        String degree = ed.degree() + (hasText(ed.fieldOfStudy()) ? " in " + ed.fieldOfStudy() : "");
                        String left = ed.institution() + " - " + degree;
                        String right = hasText(ed.graduationYear()) ? "Expected " + ed.graduationYear() : "";
                        y = drawLeftRightLine(cs, fonts.bold(), fonts.regular(), bodyFontSize, left, right, MARGIN_X, contentWidth, y);

                        List<String> details = new ArrayList<>();
                        if (hasText(ed.scoreValue())) {
                            String label = hasText(ed.scoreLabel()) ? ed.scoreLabel() : "Score";
                            details.add(label + ": " + ed.scoreValue());
                        }
                        if (!ed.coursework().isEmpty()) {
                            details.add("Coursework: " + String.join(", ", ed.coursework()));
                        }
                        if (!details.isEmpty()) {
                            y = drawWrappedText(cs, fonts.regular(), bodyFontSize - 0.3f, String.join(" | ", details),
                                    MARGIN_X, contentWidth, y, leading, TEXT_MUTED);
                        }
                        y -= 2f;
                    }
                    y -= (compact ? 3f : 5f);
                }

                // Technical Skills
                if (!profile.skills().isEmpty() && !overflowed) {
                    y = drawSectionHeader(cs, fonts.bold(), "TECHNICAL SKILLS", MARGIN_X, contentWidth, y);
                    Map<String, List<String>> grouped = new LinkedHashMap<>();
                    for (CandidateProfileData.SkillEntry sk : profile.skills()) {
                        String cat = hasText(sk.category()) ? sk.category() : "Skills";
                        grouped.computeIfAbsent(cat, k -> new ArrayList<>()).add(sk.name());
                    }
                    for (var entry : grouped.entrySet()) {
                        if (y < BOTTOM_MARGIN + 14f) { overflowed = true; break; }
                        String line = entry.getKey() + ": " + String.join(", ", entry.getValue());
                        y = drawWrappedBoldPrefix(cs, fonts.bold(), fonts.regular(), bodyFontSize,
                                entry.getKey() + ": ", String.join(", ", entry.getValue()),
                                MARGIN_X, contentWidth, y, leading);
                    }
                    y -= (compact ? 3f : 5f);
                }

                // Experience (if present)
                if (!profile.experience().isEmpty() && !overflowed) {
                    y = drawSectionHeader(cs, fonts.bold(), "EXPERIENCE", MARGIN_X, contentWidth, y);
                    for (CandidateProfileData.ExperienceEntry exp : profile.experience()) {
                        if (y < BOTTOM_MARGIN + 20f) { overflowed = true; break; }
                        String dates = joinNonBlank(exp.startDate(), exp.current() ? "Present" : exp.endDate(), " - ");
                        y = drawLeftRightLine(cs, fonts.bold(), fonts.regular(), bodyFontSize,
                                exp.role() + " - " + exp.company(), dates, MARGIN_X, contentWidth, y);
                        for (String b : exp.bullets()) {
                            if (y < BOTTOM_MARGIN + 14f) { overflowed = true; break; }
                            y = drawBullet(cs, fonts.regular(), bodyFontSize, b, MARGIN_X, contentWidth, y, leading);
                        }
                        y -= 2f;
                    }
                    y -= (compact ? 3f : 5f);
                }

                // Projects
                if (!profile.projects().isEmpty() && !overflowed) {
                    y = drawSectionHeader(cs, fonts.bold(), "PROJECTS", MARGIN_X, contentWidth, y);
                    int maxBullets = compact ? 2 : 3;
                    for (CandidateProfileData.ProjectEntry proj : profile.projects()) {
                        if (y < BOTTOM_MARGIN + 20f) { overflowed = true; break; }
                        String right = "";
                        String linkUrl = null;
                        if (proj.deploymentStatus() == CandidateProfileData.DeploymentStatus.NOT_DEPLOYED) {
                            right = "[Not Yet Deployed]";
                        } else if (hasText(proj.repoUrl())) {
                            right = "GitHub";
                            linkUrl = normalizeHttp(proj.repoUrl());
                        }
                        String titleLine = proj.name() + (proj.techStack().isEmpty() ? "" : " | " + String.join(", ", proj.techStack()));
                        y = drawProjectHeader(cs, page, fonts.bold(), fonts.italic(), fonts.regular(), bodyFontSize,
                                proj.name(), proj.techStack(), right, linkUrl, MARGIN_X, contentWidth, y);

                        List<String> bullets = proj.bullets().stream().limit(maxBullets).toList();
                        for (String b : bullets) {
                            if (y < BOTTOM_MARGIN + 14f) { overflowed = true; break; }
                            y = drawBullet(cs, fonts.regular(), bodyFontSize, b, MARGIN_X, contentWidth, y, leading);
                        }
                        y -= (compact ? 1.5f : 3f);
                    }
                    y -= (compact ? 2f : 4f);
                }

                // Achievements
                if (!profile.achievements().isEmpty() && !overflowed) {
                    y = drawSectionHeader(cs, fonts.bold(), "ACHIEVEMENTS", MARGIN_X, contentWidth, y);
                    for (CandidateProfileData.AchievementEntry ach : profile.achievements()) {
                        if (y < BOTTOM_MARGIN + 14f) { overflowed = true; break; }
                        String text = hasText(ach.description()) ? ach.description() : ach.title();
                        y = drawBullet(cs, fonts.regular(), bodyFontSize, text, MARGIN_X, contentWidth, y, leading);
                    }
                    y -= (compact ? 2f : 4f);
                }

                // Leadership & Positions
                if (!profile.positionsOfResponsibility().isEmpty() && !overflowed) {
                    y = drawSectionHeader(cs, fonts.bold(), "POSITIONS OF RESPONSIBILITY", MARGIN_X, contentWidth, y);
                    for (CandidateProfileData.PositionEntry pos : profile.positionsOfResponsibility()) {
                        if (y < BOTTOM_MARGIN + 16f) { overflowed = true; break; }
                        String title = pos.title() + (hasText(pos.organization()) ? " - " + pos.organization() : "");
                        y = drawLeftRightLine(cs, fonts.bold(), fonts.regular(), bodyFontSize,
                                title, safe(pos.duration()), MARGIN_X, contentWidth, y);
                        for (String b : pos.bullets()) {
                            if (y < BOTTOM_MARGIN + 12f) { overflowed = true; break; }
                            y = drawBullet(cs, fonts.regular(), bodyFontSize, b, MARGIN_X, contentWidth, y, leading);
                        }
                    }
                    y -= 2f;
                }

                // Certifications
                if (!profile.certifications().isEmpty() && !overflowed) {
                    y = drawSectionHeader(cs, fonts.bold(), "CERTIFICATIONS", MARGIN_X, contentWidth, y);
                    for (CandidateProfileData.CertificationEntry cert : profile.certifications()) {
                        if (y < BOTTOM_MARGIN + 12f) { overflowed = true; break; }
                        String line = cert.name() + (hasText(cert.issuer()) ? " - " + cert.issuer() : "");
                        y = drawBullet(cs, fonts.regular(), bodyFontSize, line, MARGIN_X, contentWidth, y, leading);
                    }
                }
            }

            doc.save(out);
            return new RenderAttempt(out.toByteArray(), doc.getNumberOfPages(), overflowed);
        }
    }

    private FontBundle loadFonts(PDDocument doc) throws IOException {
        PDFont regular = tryLoadTtf(doc, REGULAR_FONT_PATHS);
        PDFont bold = tryLoadTtf(doc, BOLD_FONT_PATHS);
        PDFont italic = tryLoadTtf(doc, ITALIC_FONT_PATHS);

        if (regular == null) regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
        if (bold == null) bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
        if (italic == null) italic = new PDType1Font(Standard14Fonts.FontName.HELVETICA_OBLIQUE);
        return new FontBundle(regular, bold, italic);
    }

    private PDFont tryLoadTtf(PDDocument doc, List<String> paths) {
        for (String p : paths) {
            File f = new File(p);
            if (f.exists() && f.isFile()) {
                try {
                    return PDType0Font.load(doc, f);
                } catch (IOException ignored) {
                    // try next font path
                }
            }
        }
        return null;
    }

    private float drawCenteredText(PDPageContentStream cs, PDFont font, float size, String text, float pageWidth, float y, Color color) throws IOException {
        String clean = sanitizeText(text);
        float w = font.getStringWidth(clean) / 1000f * size;
        float x = Math.max(MARGIN_X, (pageWidth - w) / 2f);
        cs.beginText();
        cs.setFont(font, size);
        cs.setNonStrokingColor(color);
        cs.newLineAtOffset(x, y);
        cs.showText(clean);
        cs.endText();
        return y - (size + 2f);
    }

    private float drawContactRow(
            PDPageContentStream cs, PDPage page, PDFont font, float size,
            CandidateProfileData.PersonalInfo info, float pageWidth, float y
    ) throws IOException {
        record ContactSegment(String label, String uri) {}
        List<ContactSegment> segments = new ArrayList<>();
        if (hasText(info.location())) segments.add(new ContactSegment(info.location().trim(), null));
        if (hasText(info.phone())) segments.add(new ContactSegment(info.phone().trim(), null));
        if (hasText(info.email())) segments.add(new ContactSegment(info.email().trim(), "mailto:" + info.email().trim()));
        if (hasText(info.linkedinUrl())) segments.add(new ContactSegment("LinkedIn", normalizeHttp(info.linkedinUrl())));
        if (hasText(info.githubUrl())) segments.add(new ContactSegment("GitHub", normalizeHttp(info.githubUrl())));
        if (hasText(info.leetcodeUrl())) segments.add(new ContactSegment("LeetCode", normalizeHttp(info.leetcodeUrl())));
        if (hasText(info.portfolioUrl())) segments.add(new ContactSegment("Portfolio", normalizeHttp(info.portfolioUrl())));

        if (segments.isEmpty()) return y;

        String sep = "  |  ";
        float totalW = 0f;
        for (int i = 0; i < segments.size(); i++) {
            totalW += widthOf(font, size, segments.get(i).label());
            if (i < segments.size() - 1) totalW += widthOf(font, size, sep);
        }

        float x = Math.max(MARGIN_X, (pageWidth - totalW) / 2f);
        for (int i = 0; i < segments.size(); i++) {
            ContactSegment seg = segments.get(i);
            String text = sanitizeText(seg.label());
            float w = widthOf(font, size, text);
            cs.beginText();
            cs.setFont(font, size);
            cs.setNonStrokingColor(seg.uri() != null ? LINK_BLUE : TEXT_MUTED);
            cs.newLineAtOffset(x, y);
            cs.showText(text);
            cs.endText();

            if (seg.uri() != null) {
                addLinkAnnotation(page, x, y - 2f, w, size + 3f, seg.uri());
            }
            x += w;

            if (i < segments.size() - 1) {
                float sepW = widthOf(font, size, sep);
                cs.beginText();
                cs.setFont(font, size);
                cs.setNonStrokingColor(TEXT_MUTED);
                cs.newLineAtOffset(x, y);
                cs.showText(sep);
                cs.endText();
                x += sepW;
            }
        }
        return y - (size + 3f);
    }

    private float drawSectionHeader(PDPageContentStream cs, PDFont bold, String title, float x, float width, float y) throws IOException {
        cs.beginText();
        cs.setFont(bold, 10.5f);
        cs.setNonStrokingColor(TEXT_DARK);
        cs.newLineAtOffset(x, y);
        cs.showText(title);
        cs.endText();

        float lineY = y - 3.5f;
        cs.setStrokingColor(RULE_GRAY);
        cs.setLineWidth(0.75f);
        cs.moveTo(x, lineY);
        cs.lineTo(x + width, lineY);
        cs.stroke();
        return lineY - 11f;
    }

    private float drawLeftRightLine(
            PDPageContentStream cs, PDFont leftFont, PDFont rightFont, float size,
            String left, String right, float x, float width, float y
    ) throws IOException {
        String cleanLeft = sanitizeText(left);
        String cleanRight = sanitizeText(right);
        cs.beginText();
        cs.setFont(leftFont, size);
        cs.setNonStrokingColor(TEXT_DARK);
        cs.newLineAtOffset(x, y);
        cs.showText(cleanLeft);
        cs.endText();

        if (!cleanRight.isBlank()) {
            float rw = widthOf(rightFont, size - 0.5f, cleanRight);
            cs.beginText();
            cs.setFont(rightFont, size - 0.5f);
            cs.setNonStrokingColor(TEXT_MUTED);
            cs.newLineAtOffset(x + width - rw, y);
            cs.showText(cleanRight);
            cs.endText();
        }
        return y - (size + 3f);
    }

    private float drawProjectHeader(
            PDPageContentStream cs, PDPage page, PDFont bold, PDFont italic, PDFont regular, float size,
            String name, List<String> stack, String rightLabel, String linkUrl, float x, float width, float y
    ) throws IOException {
        String cleanName = sanitizeText(name);
        cs.beginText();
        cs.setFont(bold, size);
        cs.setNonStrokingColor(TEXT_DARK);
        cs.newLineAtOffset(x, y);
        cs.showText(cleanName);
        cs.endText();

        float curX = x + widthOf(bold, size, cleanName);
        if (!stack.isEmpty()) {
            String stackText = sanitizeText("  |  " + String.join(", ", stack));
            cs.beginText();
            cs.setFont(italic, size - 0.4f);
            cs.setNonStrokingColor(TEXT_MUTED);
            cs.newLineAtOffset(curX, y);
            cs.showText(stackText);
            cs.endText();
        }

        if (hasText(rightLabel)) {
            String cleanRight = sanitizeText(rightLabel);
            float rw = widthOf(regular, size - 0.6f, cleanRight);
            float rx = x + width - rw;
            cs.beginText();
            cs.setFont(regular, size - 0.6f);
            cs.setNonStrokingColor(linkUrl != null ? LINK_BLUE : TEXT_MUTED);
            cs.newLineAtOffset(rx, y);
            cs.showText(cleanRight);
            cs.endText();
            if (linkUrl != null) {
                addLinkAnnotation(page, rx, y - 2f, rw, size + 2f, linkUrl);
            }
        }
        return y - (size + 3f);
    }

    private float drawWrappedBoldPrefix(
            PDPageContentStream cs, PDFont bold, PDFont regular, float size,
            String prefix, String rest, float x, float width, float y, float leading
    ) throws IOException {
        String cleanPrefix = sanitizeText(prefix);
        float pw = widthOf(bold, size, cleanPrefix);
        cs.beginText();
        cs.setFont(bold, size);
        cs.setNonStrokingColor(TEXT_DARK);
        cs.newLineAtOffset(x, y);
        cs.showText(cleanPrefix);
        cs.endText();

        List<String> lines = wrapWords(sanitizeText(rest), regular, size, width - pw);
        if (!lines.isEmpty()) {
            cs.beginText();
            cs.setFont(regular, size);
            cs.setNonStrokingColor(TEXT_DARK);
            cs.newLineAtOffset(x + pw, y);
            cs.showText(lines.get(0));
            cs.endText();
            y -= leading;
            for (int i = 1; i < lines.size(); i++) {
                cs.beginText();
                cs.setFont(regular, size);
                cs.setNonStrokingColor(TEXT_DARK);
                cs.newLineAtOffset(x + 12f, y);
                cs.showText(lines.get(i));
                cs.endText();
                y -= leading;
            }
        } else {
            y -= leading;
        }
        return y;
    }

    private float drawBullet(
            PDPageContentStream cs, PDFont font, float size, String text,
            float x, float width, float y, float leading
    ) throws IOException {
        String bulletPrefix = "-  ";
        float indent = widthOf(font, size, bulletPrefix);
        List<String> lines = wrapWords(sanitizeText(text), font, size, width - indent - 6f);
        for (int i = 0; i < lines.size(); i++) {
            cs.beginText();
            cs.setFont(font, size);
            cs.setNonStrokingColor(TEXT_DARK);
            cs.newLineAtOffset(x + 6f + (i == 0 ? 0f : indent), y);
            cs.showText((i == 0 ? bulletPrefix : "") + lines.get(i));
            cs.endText();
            y -= leading;
        }
        return y;
    }

    private float drawWrappedText(
            PDPageContentStream cs, PDFont font, float size, String text,
            float x, float width, float y, float leading, Color color
    ) throws IOException {
        for (String line : wrapWords(sanitizeText(text), font, size, width)) {
            cs.beginText();
            cs.setFont(font, size);
            cs.setNonStrokingColor(color);
            cs.newLineAtOffset(x, y);
            cs.showText(line);
            cs.endText();
            y -= leading;
        }
        return y;
    }

    private List<String> wrapWords(String text, PDFont font, float size, float maxWidth) throws IOException {
        if (text.isBlank()) return List.of();
        String[] words = text.split("\\s+");
        List<String> lines = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String word : words) {
            String candidate = current.isEmpty() ? word : current + " " + word;
            if (widthOf(font, size, candidate) <= maxWidth) {
                current.setLength(0);
                current.append(candidate);
            } else {
                if (!current.isEmpty()) {
                    lines.add(current.toString());
                    current.setLength(0);
                }
                current.append(word);
            }
        }
        if (!current.isEmpty()) {
            lines.add(current.toString());
        }
        return lines;
    }

    private void addLinkAnnotation(PDPage page, float x, float y, float w, float h, String uri) throws IOException {
        PDAnnotationLink link = new PDAnnotationLink();
        PDBorderStyleDictionary border = new PDBorderStyleDictionary();
        border.setWidth(0);
        link.setBorderStyle(border);
        link.setRectangle(new PDRectangle(x, y, w, h));
        PDActionURI action = new PDActionURI();
        action.setURI(uri);
        link.setAction(action);
        page.getAnnotations().add(link);
    }

    private float widthOf(PDFont font, float size, String text) throws IOException {
        return font.getStringWidth(text) / 1000f * size;
    }

    private String sanitizeText(String text) {
        if (text == null) return "";
        return text.replace('\u2013', '-')
                .replace('\u2014', '-')
                .replace('\u2022', '-')
                .replace('\u00A0', ' ')
                .replaceAll("[\\r\\n]+", " ")
                .trim();
    }

    private String normalizeHttp(String url) {
        String u = url.trim();
        return u.startsWith("http://") || u.startsWith("https://") ? u : "https://" + u;
    }

    private boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    private String safe(String s) {
        return s == null ? "" : s.trim();
    }

    private String joinNonBlank(String a, String b, String sep) {
        if (hasText(a) && hasText(b)) return a.trim() + sep + b.trim();
        if (hasText(a)) return a.trim();
        if (hasText(b)) return b.trim();
        return "";
    }

    private record FontBundle(PDFont regular, PDFont bold, PDFont italic) {}
    private record RenderAttempt(byte[] pdfBytes, int pageCount, boolean overflowed) {}
    public record RenderOutcome(byte[] pdfBytes, int pageCount, boolean overflowDetected, boolean autoCompacted) {}
}
