package com.resumeforge.generator;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/resumes")
public class ResumeController {

    private final ResumeGenerationService generationService;

    public ResumeController(ResumeGenerationService generationService) {
        this.generationService = generationService;
    }

    @PostMapping("/generate")
    public ResumeGenerationService.ResumeVersionDetails generate(@RequestBody GenerateResumeRequest request) {
        return generationService.generate(
                request.jobDescriptionId(),
                request.targetTrack(),
                request.versionLabel(),
                request.proposedNewClaims(),
                request.approvedClaims()
        );
    }

    @GetMapping
    public List<ResumeGenerationService.ResumeVersionSummary> listVersions() {
        return generationService.listVersions();
    }

    @GetMapping("/{id}")
    public ResumeGenerationService.ResumeVersionDetails getVersion(@PathVariable Long id) {
        return generationService.getVersion(id);
    }

    @PostMapping("/{id}/clean-metadata")
    public ResumeGenerationService.ResumeVersionDetails cleanMetadata(@PathVariable Long id) {
        return generationService.cleanMetadata(id);
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> downloadPdf(
            @PathVariable Long id,
            @RequestParam(defaultValue = "false") boolean cleaned,
            @RequestParam(defaultValue = "false") boolean inline
    ) {
        ResumeVersion version = generationService.getEntity(id);
        byte[] bytes = (cleaned && version.getCleanedPdfBytes() != null)
                ? version.getCleanedPdfBytes()
                : version.getPdfBytes();

        String filename = sanitizeFilename(version.getVersionLabel()) + (cleaned ? "-cleaned" : "") + ".pdf";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        ContentDisposition disposition = inline
                ? ContentDisposition.inline().filename(filename).build()
                : ContentDisposition.attachment().filename(filename).build();
        headers.setContentDisposition(disposition);
        return ResponseEntity.ok().headers(headers).body(bytes);
    }

    @GetMapping("/{id}/tex")
    public ResponseEntity<byte[]> downloadTex(@PathVariable Long id) {
        ResumeVersion version = generationService.getEntity(id);
        String filename = sanitizeFilename(version.getVersionLabel()) + ".tex";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.TEXT_PLAIN);
        headers.setContentDisposition(ContentDisposition.attachment().filename(filename).build());
        return ResponseEntity.ok().headers(headers).body(version.getLatexSource().getBytes(StandardCharsets.UTF_8));
    }

    private String sanitizeFilename(String name) {
        if (name == null || name.isBlank()) return "resume";
        return name.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    public record GenerateResumeRequest(
            Long jobDescriptionId,
            String targetTrack,
            String versionLabel,
            List<String> proposedNewClaims,
            List<String> approvedClaims
    ) {}
}
