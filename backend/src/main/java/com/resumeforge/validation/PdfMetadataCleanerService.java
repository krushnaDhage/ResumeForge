package com.resumeforge.validation;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

/**
 * Strips unnecessary metadata (Creator, Producer, Subject, Keywords, Dates, XMP stream)
 * while preserving document content streams, embedded fonts, and clickable link annotations,
 * then re-validates the cleaned PDF.
 */
@Service
public class PdfMetadataCleanerService {

    private final AdvancedPdfValidationService validationService;

    public PdfMetadataCleanerService(AdvancedPdfValidationService validationService) {
        this.validationService = validationService;
    }

    public CleanedPdfResult cleanAndRevalidate(byte[] originalPdfBytes, String cleanTitle) {
        PdfValidationReport beforeReport = validationService.validate(originalPdfBytes);

        byte[] cleanedBytes;
        try (PDDocument doc = Loader.loadPDF(originalPdfBytes);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            PDDocumentInformation info = doc.getDocumentInformation();
            if (info != null) {
                for (String key : List.copyOf(info.getMetadataKeys())) {
                    info.setCustomMetadataValue(key, null);
                }
                info.setAuthor(null);
                info.setCreator(null);
                info.setProducer(null);
                info.setSubject(null);
                info.setKeywords(null);
                info.setCreationDate(null);
                info.setModificationDate(null);
                if (cleanTitle != null && !cleanTitle.isBlank()) {
                    info.setTitle(cleanTitle.trim());
                } else {
                    info.setTitle(null);
                }
                doc.setDocumentInformation(info);
            }

            // Remove XMP metadata stream while preserving structure & links
            doc.getDocumentCatalog().setMetadata(null);

            doc.save(out);
            cleanedBytes = out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to clean PDF metadata: " + ex.getMessage(), ex);
        }

        PdfValidationReport afterReport = validationService.validate(cleanedBytes);
        return new CleanedPdfResult(cleanedBytes, beforeReport, afterReport);
    }

    public record CleanedPdfResult(
            byte[] cleanedPdfBytes,
            PdfValidationReport beforeReport,
            PdfValidationReport afterReport
    ) {}
}
