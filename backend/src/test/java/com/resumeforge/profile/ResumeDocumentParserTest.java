package com.resumeforge.profile;

import com.resumeforge.exception.InvalidResumeFileException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.*;

class ResumeDocumentParserTest {

    private final ResumeDocumentParser parser = new ResumeDocumentParser();

    @Test
    void parsesValidPdfResume() throws Exception {
        byte[] pdfBytes;
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 11);
                cs.newLineAtOffset(50, 750);
                cs.showText("Aarav Kulkarni");
                cs.newLineAtOffset(0, -18);
                cs.showText("aarav@example.com | https://github.com/aarav-dev");
                cs.newLineAtOffset(0, -18);
                cs.showText("EDUCATION");
                cs.newLineAtOffset(0, -16);
                cs.showText("WCE Sangli | B.Tech Information Technology | CGPA: 9.00/10 | 2028");
                cs.newLineAtOffset(0, -18);
                cs.showText("SKILLS");
                cs.newLineAtOffset(0, -16);
                cs.showText("Backend: Java, Spring Boot, PostgreSQL, Redis, Docker, JUnit, AWS");
                cs.endText();
            }
            doc.save(out);
            pdfBytes = out.toByteArray();
        }

        ResumeDocumentParser.ParsedResumeResult result = parser.parse(pdfBytes, "master-resume.pdf");
        assertThat(result.extractedText()).contains("WCE Sangli", "9.00/10");
        assertThat(result.profileData().personalInfo().email()).isEqualTo("aarav@example.com");
        assertThat(result.profileData().skills()).extracting(CandidateProfileData.SkillEntry::name)
                .contains("Java", "Spring Boot", "Redis", "Docker");
    }

    @Test
    void parsesValidDocxResume() throws Exception {
        byte[] docxBytes;
        try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            addPara(doc, "Test Candidate");
            addPara(doc, "candidate@example.org");
            addPara(doc, "SKILLS");
            addPara(doc, "Java, Docker, JUnit, AWS, Redis");
            addPara(doc, "ACHIEVEMENTS");
            addPara(doc, "- Solved 350+ LeetCode problems");
            doc.write(out);
            docxBytes = out.toByteArray();
        }

        ResumeDocumentParser.ParsedResumeResult result = parser.parse(docxBytes, "resume.docx");
        assertThat(result.extractedText()).contains("Solved 350+ LeetCode problems");
        assertThat(result.profileData().skills()).extracting(CandidateProfileData.SkillEntry::name)
                .contains("Java", "Docker", "JUnit", "AWS", "Redis");
    }

    @Test
    void rejectsMalformedOrUnsupportedFiles() {
        assertThatThrownBy(() -> parser.parse(new byte[0], "empty.pdf"))
                .isInstanceOf(InvalidResumeFileException.class);

        assertThatThrownBy(() -> parser.parse("not-a-pdf".getBytes(StandardCharsets.UTF_8), "corrupt.pdf"))
                .isInstanceOf(InvalidResumeFileException.class);

        assertThatThrownBy(() -> parser.parse("plain text".getBytes(StandardCharsets.UTF_8), "notes.txt"))
                .isInstanceOf(InvalidResumeFileException.class);
    }

    private void addPara(XWPFDocument doc, String text) {
        XWPFParagraph p = doc.createParagraph();
        p.createRun().setText(text);
    }
}
