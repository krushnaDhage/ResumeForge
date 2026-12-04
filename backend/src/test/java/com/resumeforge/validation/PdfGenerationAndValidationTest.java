package com.resumeforge.validation;

import com.resumeforge.config.ResumeForgeProperties;
import com.resumeforge.generator.LatexTemplateRenderer;
import com.resumeforge.generator.PdfBoxResumeRenderer;
import com.resumeforge.generator.ResumeCompilerService;
import com.resumeforge.profile.CandidateProfileData;
import com.resumeforge.profile.VerifiedProfileSeeder;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.state.RenderingMode;
import org.apache.pdfbox.pdmodel.interactive.action.PDActionURI;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.io.ByteArrayOutputStream;

import static org.assertj.core.api.Assertions.assertThat;

class PdfGenerationAndValidationTest {

    private final VerifiedProfileSeeder seeder = new VerifiedProfileSeeder();
    private final LatexTemplateRenderer latexRenderer = new LatexTemplateRenderer();
    private final PdfBoxResumeRenderer pdfBoxRenderer = new PdfBoxResumeRenderer();
    private final AdvancedPdfValidationService validationService = new AdvancedPdfValidationService();
    private final PdfMetadataCleanerService cleanerService = new PdfMetadataCleanerService(validationService);

    @Test
    void generatesSinglePageA4WithLinksAndPassesMetadataCleaning() throws Exception {
        CandidateProfileData base = seeder.buildVerifiedBaseline();
        CandidateProfileData withLinks = new CandidateProfileData(
                new CandidateProfileData.PersonalInfo(
                        "Candidate Verified Profile",
                        "B.Tech IT | Java Backend & SDE",
                        "candidate@example.com",
                        "+91-9000000000",
                        "Sangli, India",
                        "https://linkedin.com/in/candidate",
                        "https://github.com/candidate",
                        "",
                        "https://leetcode.com/u/candidate"
                ),
                base.education(), base.experience(), base.projects(),
                base.skills(), base.achievements(), base.positionsOfResponsibility(),
                base.certifications(), base.rawNotes()
        );

        ResumeCompilerService compiler = new ResumeCompilerService(
                latexRenderer, pdfBoxRenderer,
                new ResumeForgeProperties(null, null, null, new ResumeForgeProperties.Latex("pdflatex", 15))
        );
        ResumeCompilerService.CompileResult compiled = compiler.compile(withLinks);

        assertThat(compiled.pageCount()).isEqualTo(1);
        assertThat(compiled.overflowDetected()).isFalse();
        assertThat(compiled.latexSource()).contains("\\documentclass[a4paper", "WCE Sangli", "Universal MCDM Platform", "InternEval");

        // Verify PDF content via PDFBox
        try (PDDocument doc = Loader.loadPDF(compiled.pdfBytes())) {
            String text = new PDFTextStripper().getText(doc);
            assertThat(text).contains("WCE Sangli", "9.00/10", "95.20%", "350+ LeetCode",
                    "Online Banking and Fraud Detection System", "Universal MCDM Platform",
                    "19", "InternEval", "SAIT Secretary", "Docker", "JUnit", "AWS", "Redis");
        }

        // Validate & clean metadata
        PdfMetadataCleanerService.CleanedPdfResult cleaned = cleanerService.cleanAndRevalidate(compiled.pdfBytes(), "Resume");
        PdfValidationReport after = cleaned.afterReport();

        assertThat(after.pageCount()).isEqualTo(1);
        assertThat(after.failedCount()).isZero();
        assertThat(after.extractedLinks()).containsExactlyInAnyOrder(
                "mailto:candidate@example.com",
                "https://linkedin.com/in/candidate",
                "https://github.com/candidate",
                "https://leetcode.com/u/candidate"
        );
        assertThat(after.checks())
                .filteredOn(c -> c.id().equals("UNNECESSARY_METADATA"))
                .first()
                .extracting(PdfValidationReport.ValidationCheck::status)
                .isEqualTo(PdfValidationReport.CheckStatus.PASS);
    }

    @Test
    void detectsInvisibleTextWhiteOnWhiteAndBrokenHyperlink() throws Exception {
        byte[] adversarialPdf;
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);

            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(font, 11);
                cs.setNonStrokingColor(Color.BLACK);
                cs.newLineAtOffset(50, 750);
                cs.showText("Visible Resume Content for Testing ATS Validator with enough characters to extract cleanly.");
                cs.endText();

                // Invisible text (RenderingMode.NEITHER)
                cs.beginText();
                cs.setFont(font, 10);
                cs.setRenderingMode(RenderingMode.NEITHER);
                cs.newLineAtOffset(50, 720);
                cs.showText("hidden-keyword-stuffing");
                cs.endText();

                // White-on-white text
                cs.beginText();
                cs.setFont(font, 10);
                cs.setRenderingMode(RenderingMode.FILL);
                cs.setNonStrokingColor(Color.WHITE);
                cs.newLineAtOffset(50, 700);
                cs.showText("white-hidden-text");
                cs.endText();
            }

            // Broken hyperlink annotation
            PDAnnotationLink brokenLink = new PDAnnotationLink();
            brokenLink.setRectangle(new PDRectangle(50, 740, 120, 15));
            PDActionURI uri = new PDActionURI();
            uri.setURI("javascript:alert(1)");
            brokenLink.setAction(uri);
            page.getAnnotations().add(brokenLink);

            doc.save(out);
            adversarialPdf = out.toByteArray();
        }

        PdfValidationReport report = validationService.validate(adversarialPdf);
        assertThat(report.overallStatus()).isEqualTo("FAIL");
        assertThat(report.checks()).anySatisfy(c -> {
            assertThat(c.id()).isEqualTo("INVISIBLE_TEXT");
            assertThat(c.status()).isEqualTo(PdfValidationReport.CheckStatus.FAIL);
        });
        assertThat(report.checks()).anySatisfy(c -> {
            assertThat(c.id()).isEqualTo("WHITE_ON_WHITE_TEXT");
            assertThat(c.status()).isEqualTo(PdfValidationReport.CheckStatus.FAIL);
        });
        assertThat(report.checks()).anySatisfy(c -> {
            assertThat(c.id()).isEqualTo("HYPERLINK_ANNOTATIONS");
            assertThat(c.status()).isEqualTo(PdfValidationReport.CheckStatus.FAIL);
        });
    }
}
