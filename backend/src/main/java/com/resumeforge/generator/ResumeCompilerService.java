package com.resumeforge.generator;

import com.resumeforge.config.ResumeForgeProperties;
import com.resumeforge.profile.CandidateProfileData;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Comparator;
import java.util.concurrent.TimeUnit;

@Service
public class ResumeCompilerService {

    private static final Logger log = LoggerFactory.getLogger(ResumeCompilerService.class);

    private final LatexTemplateRenderer latexRenderer;
    private final PdfBoxResumeRenderer pdfBoxRenderer;
    private final ResumeForgeProperties properties;

    public ResumeCompilerService(
            LatexTemplateRenderer latexRenderer,
            PdfBoxResumeRenderer pdfBoxRenderer,
            ResumeForgeProperties properties
    ) {
        this.latexRenderer = latexRenderer;
        this.pdfBoxRenderer = pdfBoxRenderer;
        this.properties = properties;
    }

    public CompileResult compile(CandidateProfileData profile) {
        String standardTex = latexRenderer.render(profile, false);
        String compiler = properties.latex() != null && properties.latex().compiler() != null
                ? properties.latex().compiler() : "pdflatex";

        if (isCompilerAvailable(compiler)) {
            try {
                CompileAttempt first = runPdflatex(compiler, standardTex);
                if (first.pageCount() <= 1) {
                    return new CompileResult(standardTex, first.pdfBytes(), "PDFLATEX", first.pageCount(), false);
                }
                String compactTex = latexRenderer.render(profile, true);
                CompileAttempt second = runPdflatex(compiler, compactTex);
                return new CompileResult(compactTex, second.pdfBytes(), "PDFLATEX", second.pageCount(), second.pageCount() > 1);
            } catch (Exception ex) {
                log.warn("LaTeX compilation failed ({}); falling back to deterministic PDFBox ATS renderer.", ex.getMessage());
            }
        }

        PdfBoxResumeRenderer.RenderOutcome outcome = pdfBoxRenderer.renderSinglePageA4(profile);
        String effectiveTex = outcome.autoCompacted() ? latexRenderer.render(profile, true) : standardTex;
        return new CompileResult(effectiveTex, outcome.pdfBytes(), "PDFBOX_ATS_RENDERER", outcome.pageCount(), outcome.overflowDetected());
    }

    private boolean isCompilerAvailable(String compiler) {
        try {
            Process proc = new ProcessBuilder(compiler, "--version")
                    .redirectErrorStream(true)
                    .start();
            boolean finished = proc.waitFor(3, TimeUnit.SECONDS);
            return finished && proc.exitValue() == 0;
        } catch (Exception ex) {
            return false;
        }
    }

    private CompileAttempt runPdflatex(String compiler, String texSource) throws IOException, InterruptedException {
        Path tempDir = Files.createTempDirectory("resumeforge-tex-");
        try {
            Path texFile = tempDir.resolve("resume.tex");
            Files.writeString(texFile, texSource, StandardCharsets.UTF_8);

            int timeoutSec = properties.latex() != null && properties.latex().timeoutSeconds() > 0
                    ? properties.latex().timeoutSeconds() : 30;

            for (int pass = 0; pass < 2; pass++) {
                Process proc = new ProcessBuilder(compiler, "-interaction=nonstopmode", "-halt-on-error", "resume.tex")
                        .directory(tempDir.toFile())
                        .redirectErrorStream(true)
                        .start();
                boolean finished = proc.waitFor(timeoutSec, TimeUnit.SECONDS);
                if (!finished) {
                    proc.destroyForcibly();
                    throw new IllegalStateException("LaTeX compiler timed out");
                }
                if (proc.exitValue() != 0) {
                    String out = new String(proc.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                    throw new IllegalStateException("pdflatex exited with " + proc.exitValue() + ": " + out.substring(0, Math.min(400, out.length())));
                }
            }

            Path pdfFile = tempDir.resolve("resume.pdf");
            byte[] pdfBytes = Files.readAllBytes(pdfFile);
            int pages;
            try (PDDocument doc = Loader.loadPDF(pdfBytes)) {
                pages = doc.getNumberOfPages();
            }
            return new CompileAttempt(pdfBytes, pages);
        } finally {
            deleteRecursively(tempDir);
        }
    }

    private void deleteRecursively(Path dir) {
        try (var stream = Files.walk(dir)) {
            stream.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {}
            });
        } catch (IOException ignored) {}
    }

    private record CompileAttempt(byte[] pdfBytes, int pageCount) {}

    public record CompileResult(
            String latexSource,
            byte[] pdfBytes,
            String compilerUsed,
            int pageCount,
            boolean overflowDetected
    ) {}
}
