package com.resumeforge.validation;

import com.resumeforge.exception.InvalidResumeFileException;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequestMapping("/api/validation")
public class PdfValidationController {

    private final AdvancedPdfValidationService validationService;
    private final PdfMetadataCleanerService cleanerService;

    public PdfValidationController(
            AdvancedPdfValidationService validationService,
            PdfMetadataCleanerService cleanerService
    ) {
        this.validationService = validationService;
        this.cleanerService = cleanerService;
    }

    @PostMapping(value = "/inspect", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public PdfValidationReport inspectPdf(@RequestPart("file") MultipartFile file) {
        byte[] bytes = readBytes(file);
        return validationService.validate(bytes);
    }

    @PostMapping(value = "/clean-metadata", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<byte[]> cleanMetadata(
            @RequestPart("file") MultipartFile file,
            @RequestParam(required = false) String title
    ) {
        byte[] bytes = readBytes(file);
        PdfMetadataCleanerService.CleanedPdfResult result = cleanerService.cleanAndRevalidate(bytes, title);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.attachment().filename("cleaned-resume.pdf").build());
        return ResponseEntity.ok().headers(headers).body(result.cleanedPdfBytes());
    }

    private byte[] readBytes(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidResumeFileException("Uploaded PDF file is empty.");
        }
        try {
            return file.getBytes();
        } catch (IOException ex) {
            throw new InvalidResumeFileException("Failed to read uploaded PDF file.", ex);
        }
    }
}
