package com.resumeforge.validation;

import java.time.Instant;
import java.util.List;

public record PdfValidationReport(
        Instant validatedAt,
        String overallStatus,
        int passedCount,
        int warningCount,
        int failedCount,
        int pageCount,
        double pageWidthPt,
        double pageHeightPt,
        int extractedCharCount,
        List<String> extractedLinks,
        List<String> fontNames,
        List<String> metadataKeysFound,
        List<ValidationCheck> checks
) {
    public enum CheckStatus {
        PASS,
        WARN,
        FAIL
    }

    public record ValidationCheck(
            String id,
            String name,
            CheckStatus status,
            String summary,
            List<String> details
    ) {}
}
