package com.resumeforge.validation;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.contentstream.operator.color.*;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.graphics.color.PDColor;
import org.apache.pdfbox.pdmodel.graphics.state.RenderingMode;
import org.apache.pdfbox.pdmodel.interactive.action.PDAction;
import org.apache.pdfbox.pdmodel.interactive.action.PDActionURI;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotation;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.util.*;

/**
 * Performs deep technical ATS PDF validation using Apache PDFBox 3.x across 13 distinct checks.
 */
@Service
public class AdvancedPdfValidationService {

    private static final float A4_WIDTH_PT = PDRectangle.A4.getWidth();   // ~595.28
    private static final float A4_HEIGHT_PT = PDRectangle.A4.getHeight(); // ~841.89
    private static final Set<String> STOP_WORDS = Set.of(
            "and", "the", "for", "with", "using", "from", "that", "this", "into", "over", "under", "your"
    );

    public PdfValidationReport validate(byte[] pdfBytes) {
        if (pdfBytes == null || pdfBytes.length == 0) {
            throw new IllegalArgumentException("PDF byte content is empty.");
        }

        try (PDDocument doc = Loader.loadPDF(pdfBytes)) {
            List<PdfValidationReport.ValidationCheck> checks = new ArrayList<>();

            int pageCount = doc.getNumberOfPages();
            float widthPt = 0f;
            float heightPt = 0f;
            if (pageCount > 0) {
                PDRectangle box = doc.getPage(0).getMediaBox();
                widthPt = box.getWidth();
                heightPt = box.getHeight();
            }

            // 1. Page count & A4 dimensions
            checks.add(checkPageCountAndDimensions(pageCount, widthPt, heightPt));

            // Collect deep text stream telemetry
            TelemetryStripper stripper = new TelemetryStripper();
            stripper.setSortByPosition(false);
            String extractedText = stripper.getText(doc);
            String normalizedText = extractedText != null ? extractedText.trim() : "";

            // 2. Text extractability
            checks.add(checkTextExtractability(normalizedText));

            // 3. Reading order
            checks.add(checkReadingOrder(stripper.lineFragments));

            // 4 & 5. Embedded fonts & Unicode character mapping
            Set<String> allFontNames = new LinkedHashSet<>();
            checks.add(checkEmbeddedFonts(doc, allFontNames));
            checks.add(checkUnicodeMapping(doc, stripper.unmappedCount));

            // 6. Missing or garbled characters
            checks.add(checkGarbledCharacters(normalizedText));

            // 7. Hyperlink annotations
            List<String> extractedLinks = new ArrayList<>();
            checks.add(checkHyperlinks(doc, extractedLinks));

            // 8. Invisible text
            checks.add(checkInvisibleText(stripper.invisibleFragments));

            // 9. White-on-white text
            checks.add(checkWhiteOnWhiteText(stripper.whiteFragments));

            // 10. Suspicious keyword stuffing
            checks.add(checkKeywordStuffing(normalizedText));

            // 11. Duplicate text layers
            checks.add(checkDuplicateTextLayers(stripper.lineFragments));

            // 12. PDF encryption restrictions
            checks.add(checkEncryption(doc));

            // 13. Unnecessary metadata
            List<String> metadataKeys = new ArrayList<>();
            checks.add(checkMetadata(doc, metadataKeys));

            int passed = (int) checks.stream().filter(c -> c.status() == PdfValidationReport.CheckStatus.PASS).count();
            int warned = (int) checks.stream().filter(c -> c.status() == PdfValidationReport.CheckStatus.WARN).count();
            int failed = (int) checks.stream().filter(c -> c.status() == PdfValidationReport.CheckStatus.FAIL).count();

            String overall = failed > 0 ? "FAIL" : warned > 0 ? "WARN" : "PASS";

            return new PdfValidationReport(
                    Instant.now(),
                    overall,
                    passed,
                    warned,
                    failed,
                    pageCount,
                    Math.round(widthPt * 100.0) / 100.0,
                    Math.round(heightPt * 100.0) / 100.0,
                    normalizedText.length(),
                    extractedLinks,
                    List.copyOf(allFontNames),
                    metadataKeys,
                    checks
            );
        } catch (IOException ex) {
            throw new IllegalArgumentException("Failed to inspect PDF document: " + ex.getMessage(), ex);
        }
    }

    private PdfValidationReport.ValidationCheck checkPageCountAndDimensions(int pages, float w, float h) {
        boolean isOnePage = pages == 1;
        boolean isA4 = Math.abs(w - A4_WIDTH_PT) <= 6.0f && Math.abs(h - A4_HEIGHT_PT) <= 6.0f;
        if (isOnePage && isA4) {
            return new PdfValidationReport.ValidationCheck(
                    "PAGE_COUNT_DIMENSIONS",
                    "Page Count & A4 Dimensions",
                    PdfValidationReport.CheckStatus.PASS,
                    String.format("Single-page A4 confirmed (1 page, %.1f x %.1f pt).", w, h),
                    List.of()
            );
        }
        List<String> details = new ArrayList<>();
        if (!isOnePage) details.add("Expected 1 page, found " + pages + " pages.");
        if (!isA4) details.add(String.format("Expected A4 (~595.3 x 841.9 pt), found %.1f x %.1f pt.", w, h));
        return new PdfValidationReport.ValidationCheck(
                "PAGE_COUNT_DIMENSIONS",
                "Page Count & A4 Dimensions",
                PdfValidationReport.CheckStatus.FAIL,
                "Page count or A4 page geometry out of spec.",
                details
        );
    }

    private PdfValidationReport.ValidationCheck checkTextExtractability(String text) {
        if (text.length() >= 80) {
            return new PdfValidationReport.ValidationCheck(
                    "TEXT_EXTRACTABILITY",
                    "Text Extractability",
                    PdfValidationReport.CheckStatus.PASS,
                    "Extractable text layer verified (" + text.length() + " characters).",
                    List.of()
            );
        }
        return new PdfValidationReport.ValidationCheck(
                "TEXT_EXTRACTABILITY",
                "Text Extractability",
                PdfValidationReport.CheckStatus.FAIL,
                "Insufficient extractable text (" + text.length() + " characters). PDF may be image-based.",
                List.of()
        );
    }

    private PdfValidationReport.ValidationCheck checkReadingOrder(List<LineFragment> fragments) {
        if (fragments.isEmpty()) {
            return new PdfValidationReport.ValidationCheck(
                    "READING_ORDER", "Reading Order", PdfValidationReport.CheckStatus.WARN,
                    "No positioned text lines detected to verify reading order.", List.of()
            );
        }
        int upwardJumps = 0;
        List<String> details = new ArrayList<>();
        LineFragment prev = null;
        for (LineFragment frag : fragments) {
            if (prev != null && frag.page() == prev.page()) {
                // In PDFTextStripper, yDirAdj increases downward from top of page
                if (frag.y() < prev.y() - 6.0f) {
                    upwardJumps++;
                    if (details.size() < 5) {
                        details.add(String.format("Stream jumps upward from y=%.1f ('%s') to y=%.1f ('%s').",
                                prev.y(), abbreviate(prev.text()), frag.y(), abbreviate(frag.text())));
                    }
                }
            }
            prev = frag;
        }
        if (upwardJumps == 0) {
            return new PdfValidationReport.ValidationCheck(
                    "READING_ORDER", "Reading Order", PdfValidationReport.CheckStatus.PASS,
                    "Top-to-bottom linear reading order verified across " + fragments.size() + " text runs.",
                    List.of()
            );
        }
        return new PdfValidationReport.ValidationCheck(
                "READING_ORDER", "Reading Order",
                upwardJumps <= 2 ? PdfValidationReport.CheckStatus.WARN : PdfValidationReport.CheckStatus.FAIL,
                upwardJumps + " non-monotonic vertical reading order jump(s) detected (multi-column risk).",
                details
        );
    }

    private PdfValidationReport.ValidationCheck checkEmbeddedFonts(PDDocument doc, Set<String> fontNamesOut) throws IOException {
        List<String> nonEmbedded = new ArrayList<>();
        for (PDPage page : doc.getPages()) {
            PDResources res = page.getResources();
            if (res == null) continue;
            for (COSName name : res.getFontNames()) {
                PDFont font = res.getFont(name);
                if (font != null) {
                    String fname = font.getName() != null ? font.getName() : name.getName();
                    fontNamesOut.add(fname);
                    if (!font.isEmbedded()) {
                        nonEmbedded.add(fname);
                    }
                }
            }
        }
        if (fontNamesOut.isEmpty()) {
            return new PdfValidationReport.ValidationCheck(
                    "EMBEDDED_FONTS", "Embedded Fonts", PdfValidationReport.CheckStatus.WARN,
                    "No font resources found on PDF pages.", List.of()
            );
        }
        if (nonEmbedded.isEmpty()) {
            return new PdfValidationReport.ValidationCheck(
                    "EMBEDDED_FONTS", "Embedded Fonts", PdfValidationReport.CheckStatus.PASS,
                    "All " + fontNamesOut.size() + " font(s) are embedded in the PDF.",
                    List.copyOf(fontNamesOut)
            );
        }
        return new PdfValidationReport.ValidationCheck(
                "EMBEDDED_FONTS", "Embedded Fonts", PdfValidationReport.CheckStatus.FAIL,
                nonEmbedded.size() + " non-embedded font(s) found.",
                nonEmbedded
        );
    }

    private PdfValidationReport.ValidationCheck checkUnicodeMapping(PDDocument doc, int unmappedGlyphs) throws IOException {
        List<String> missingCmap = new ArrayList<>();
        for (PDPage page : doc.getPages()) {
            PDResources res = page.getResources();
            if (res == null) continue;
            for (COSName name : res.getFontNames()) {
                PDFont font = res.getFont(name);
                if (font != null && font.getCOSObject().getDictionaryObject(COSName.TO_UNICODE) == null
                        && !font.isStandard14()) {
                    missingCmap.add(font.getName());
                }
            }
        }
        if (missingCmap.isEmpty() && unmappedGlyphs == 0) {
            return new PdfValidationReport.ValidationCheck(
                    "UNICODE_MAPPING", "Unicode Character Mapping", PdfValidationReport.CheckStatus.PASS,
                    "All fonts carry valid Unicode mapping (ToUnicode CMap / Standard encoding) with 0 unmapped glyphs.",
                    List.of()
            );
        }
        List<String> details = new ArrayList<>(missingCmap);
        if (unmappedGlyphs > 0) details.add("Unmapped glyphs detected during extraction: " + unmappedGlyphs);
        return new PdfValidationReport.ValidationCheck(
                "UNICODE_MAPPING", "Unicode Character Mapping",
                unmappedGlyphs > 0 ? PdfValidationReport.CheckStatus.FAIL : PdfValidationReport.CheckStatus.WARN,
                "Unicode mapping gaps detected.",
                details
        );
    }

    private PdfValidationReport.ValidationCheck checkGarbledCharacters(String text) {
        int replacementChars = 0;
        int puaChars = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\uFFFD') replacementChars++;
            else if (c >= '\uE000' && c <= '\uF8FF') puaChars++;
        }
        boolean hasCidArtifact = text.toLowerCase(Locale.ROOT).contains("(cid:");
        if (replacementChars == 0 && puaChars == 0 && !hasCidArtifact) {
            return new PdfValidationReport.ValidationCheck(
                    "GARBLED_CHARACTERS", "Missing or Garbled Characters", PdfValidationReport.CheckStatus.PASS,
                    "Zero replacement characters, private-use glyphs, or CID artifacts detected.",
                    List.of()
            );
        }
        List<String> details = new ArrayList<>();
        if (replacementChars > 0) details.add("Unicode replacement chars (U+FFFD): " + replacementChars);
        if (puaChars > 0) details.add("Private Use Area glyphs: " + puaChars);
        if (hasCidArtifact) details.add("Unresolved (cid:N) token detected in text output.");
        return new PdfValidationReport.ValidationCheck(
                "GARBLED_CHARACTERS", "Missing or Garbled Characters", PdfValidationReport.CheckStatus.FAIL,
                "Garbled or unmapped characters found in extracted text.",
                details
        );
    }

    private PdfValidationReport.ValidationCheck checkHyperlinks(PDDocument doc, List<String> extractedLinks) throws IOException {
        List<String> broken = new ArrayList<>();
        int validCount = 0;

        for (PDPage page : doc.getPages()) {
            PDRectangle mediaBox = page.getMediaBox();
            for (PDAnnotation ann : page.getAnnotations()) {
                if (ann instanceof PDAnnotationLink link) {
                    PDAction action = link.getAction();
                    if (action instanceof PDActionURI uriAction) {
                        String rawUri = uriAction.getURI();
                        if (rawUri == null || rawUri.isBlank()) {
                            broken.add("Empty URI link annotation.");
                            continue;
                        }
                        try {
                            URI parsed = URI.create(rawUri.trim());
                            String scheme = parsed.getScheme() != null ? parsed.getScheme().toLowerCase(Locale.ROOT) : "";
                            if (!Set.of("http", "https", "mailto").contains(scheme)) {
                                broken.add("Unsupported URI scheme: " + rawUri);
                            } else if (("http".equals(scheme) || "https".equals(scheme)) && (parsed.getHost() == null || parsed.getHost().isBlank())) {
                                broken.add("Malformed HTTP/HTTPS URI missing host: " + rawUri);
                            } else if (link.getRectangle() == null || link.getRectangle().getWidth() <= 0 || link.getRectangle().getHeight() <= 0
                                    || link.getRectangle().getUpperRightX() > mediaBox.getWidth() + 5) {
                                broken.add("Link annotation has invalid bounding rectangle for URI: " + rawUri);
                            } else {
                                validCount++;
                                extractedLinks.add(rawUri);
                            }
                        } catch (IllegalArgumentException ex) {
                            broken.add("Invalid URI syntax: " + rawUri);
                        }
                    }
                }
            }
        }

        if (!broken.isEmpty()) {
            return new PdfValidationReport.ValidationCheck(
                    "HYPERLINK_ANNOTATIONS", "Hyperlink Annotations", PdfValidationReport.CheckStatus.FAIL,
                    broken.size() + " broken or invalid hyperlink annotation(s) found.",
                    broken
            );
        }
        return new PdfValidationReport.ValidationCheck(
                "HYPERLINK_ANNOTATIONS", "Hyperlink Annotations", PdfValidationReport.CheckStatus.PASS,
                validCount > 0 ? validCount + " valid clickable hyperlink annotation(s) verified." : "No broken hyperlink annotations found.",
                extractedLinks
        );
    }

    private PdfValidationReport.ValidationCheck checkInvisibleText(List<String> invisibleFragments) {
        if (invisibleFragments.isEmpty()) {
            return new PdfValidationReport.ValidationCheck(
                    "INVISIBLE_TEXT", "Invisible Text Check", PdfValidationReport.CheckStatus.PASS,
                    "Zero invisible rendering mode (Tr=3) or micro-font (<1.5pt) text detected.",
                    List.of()
            );
        }
        return new PdfValidationReport.ValidationCheck(
                "INVISIBLE_TEXT", "Invisible Text Check", PdfValidationReport.CheckStatus.FAIL,
                invisibleFragments.size() + " invisible or micro-font text fragment(s) detected.",
                invisibleFragments.stream().limit(8).toList()
        );
    }

    private PdfValidationReport.ValidationCheck checkWhiteOnWhiteText(List<String> whiteFragments) {
        if (whiteFragments.isEmpty()) {
            return new PdfValidationReport.ValidationCheck(
                    "WHITE_ON_WHITE_TEXT", "White-on-White Text Check", PdfValidationReport.CheckStatus.PASS,
                    "No white or near-white text fragments detected.",
                    List.of()
            );
        }
        return new PdfValidationReport.ValidationCheck(
                "WHITE_ON_WHITE_TEXT", "White-on-White Text Check", PdfValidationReport.CheckStatus.FAIL,
                whiteFragments.size() + " white/near-white text fragment(s) detected (ATS keyword hiding risk).",
                whiteFragments.stream().limit(8).toList()
        );
    }

    private PdfValidationReport.ValidationCheck checkKeywordStuffing(String text) {
        Map<String, Integer> freq = new HashMap<>();
        for (String token : text.toLowerCase(Locale.ROOT).split("[^a-z0-9+#.]+")) {
            if (token.length() < 3 || STOP_WORDS.contains(token) || token.matches("^\\d+$")) continue;
            freq.merge(token, 1, Integer::sum);
        }
        List<String> excessive = freq.entrySet().stream()
                .filter(e -> e.getValue() > 9)
                .map(e -> e.getKey() + " (" + e.getValue() + "x)")
                .toList();
        if (excessive.isEmpty()) {
            return new PdfValidationReport.ValidationCheck(
                    "KEYWORD_STUFFING", "Suspicious Keyword Stuffing", PdfValidationReport.CheckStatus.PASS,
                    "Term frequency distribution is natural (no abnormally repeated keywords).",
                    List.of()
            );
        }
        return new PdfValidationReport.ValidationCheck(
                "KEYWORD_STUFFING", "Suspicious Keyword Stuffing", PdfValidationReport.CheckStatus.WARN,
                "High repetition detected for " + excessive.size() + " token(s).",
                excessive
        );
    }

    private PdfValidationReport.ValidationCheck checkDuplicateTextLayers(List<LineFragment> fragments) {
        Set<String> seenPositions = new HashSet<>();
        List<String> duplicates = new ArrayList<>();
        for (LineFragment frag : fragments) {
            if (frag.text().trim().length() < 3) continue;
            String bucket = frag.page() + "|" + Math.round(frag.x()) + "|" + Math.round(frag.y()) + "|" + frag.text().trim();
            if (!seenPositions.add(bucket)) {
                duplicates.add("Duplicate text at (" + Math.round(frag.x()) + "," + Math.round(frag.y()) + "): " + abbreviate(frag.text()));
            }
        }
        if (duplicates.isEmpty()) {
            return new PdfValidationReport.ValidationCheck(
                    "DUPLICATE_TEXT_LAYERS", "Duplicate Text Layers", PdfValidationReport.CheckStatus.PASS,
                    "No overlapping duplicate text layers detected.",
                    List.of()
            );
        }
        return new PdfValidationReport.ValidationCheck(
                "DUPLICATE_TEXT_LAYERS", "Duplicate Text Layers", PdfValidationReport.CheckStatus.FAIL,
                duplicates.size() + " overlapping duplicate text run(s) detected.",
                duplicates.stream().limit(8).toList()
        );
    }

    private PdfValidationReport.ValidationCheck checkEncryption(PDDocument doc) {
        if (!doc.isEncrypted()) {
            return new PdfValidationReport.ValidationCheck(
                    "ENCRYPTION_RESTRICTIONS", "PDF Encryption & Permissions", PdfValidationReport.CheckStatus.PASS,
                    "PDF is unencrypted with unrestricted text extraction and printing.",
                    List.of()
            );
        }
        AccessPermission ap = doc.getCurrentAccessPermission();
        if (ap != null && ap.canExtractContent()) {
            return new PdfValidationReport.ValidationCheck(
                    "ENCRYPTION_RESTRICTIONS", "PDF Encryption & Permissions", PdfValidationReport.CheckStatus.WARN,
                    "PDF is encrypted, though content extraction permission is enabled.",
                    List.of()
            );
        }
        return new PdfValidationReport.ValidationCheck(
                "ENCRYPTION_RESTRICTIONS", "PDF Encryption & Permissions", PdfValidationReport.CheckStatus.FAIL,
                "PDF is encrypted with text extraction restricted.",
                List.of()
        );
    }

    private PdfValidationReport.ValidationCheck checkMetadata(PDDocument doc, List<String> metadataKeysOut) {
        PDDocumentInformation info = doc.getDocumentInformation();
        List<String> unnecessary = new ArrayList<>();
        if (info != null) {
            for (String key : info.getMetadataKeys()) {
                String val = info.getCustomMetadataValue(key);
                if (val != null && !val.isBlank()) {
                    metadataKeysOut.add(key + "=" + abbreviate(val));
                    if (!"Title".equalsIgnoreCase(key)) {
                        unnecessary.add(key);
                    }
                }
            }
        }
        if (doc.getDocumentCatalog().getMetadata() != null) {
            metadataKeysOut.add("XMP_STREAM");
            unnecessary.add("XMP_STREAM");
        }
        if (unnecessary.isEmpty()) {
            return new PdfValidationReport.ValidationCheck(
                    "UNNECESSARY_METADATA", "Metadata Hygiene", PdfValidationReport.CheckStatus.PASS,
                    "No unnecessary creator/producer/XMP metadata detected.",
                    metadataKeysOut
            );
        }
        return new PdfValidationReport.ValidationCheck(
                "UNNECESSARY_METADATA", "Metadata Hygiene", PdfValidationReport.CheckStatus.WARN,
                unnecessary.size() + " metadata field(s) present (" + String.join(", ", unnecessary) + "). Metadata cleaner recommended.",
                metadataKeysOut
        );
    }

    private String abbreviate(String s) {
        if (s == null) return "";
        String t = s.trim().replaceAll("\\s+", " ");
        return t.length() > 40 ? t.substring(0, 37) + "..." : t;
    }

    private record LineFragment(int page, float x, float y, String text) {}

    private static final class TelemetryStripper extends PDFTextStripper {
        final List<LineFragment> lineFragments = new ArrayList<>();
        final List<String> invisibleFragments = new ArrayList<>();
        final List<String> whiteFragments = new ArrayList<>();
        int unmappedCount = 0;

        TelemetryStripper() {
            super();
            addOperator(new SetNonStrokingColorSpace(this));
            addOperator(new SetNonStrokingColor(this));
            addOperator(new SetNonStrokingColorN(this));
            addOperator(new SetNonStrokingDeviceRGBColor(this));
            addOperator(new SetNonStrokingDeviceGrayColor(this));
            addOperator(new SetNonStrokingDeviceCMYKColor(this));
        }

        @Override
        protected void writeString(String text, List<TextPosition> textPositions) throws IOException {
            if (!textPositions.isEmpty()) {
                TextPosition first = textPositions.get(0);
                lineFragments.add(new LineFragment(getCurrentPageNo(), first.getXDirAdj(), first.getYDirAdj(), text));
            }
            super.writeString(text, textPositions);
        }

        @Override
        protected void processTextPosition(TextPosition text) {
            String unicode = text.getUnicode();
            if (unicode == null || unicode.isEmpty()) {
                unmappedCount++;
            }
            RenderingMode rm = getGraphicsState().getTextState().getRenderingMode();
            float fontSize = text.getFontSizeInPt();
            if (rm == RenderingMode.NEITHER || (fontSize > 0 && fontSize < 1.5f)) {
                invisibleFragments.add("Char '" + unicode + "' mode=" + rm + " size=" + fontSize + "pt");
            }
            PDColor color = getGraphicsState().getNonStrokingColor();
            if (color != null) {
                float[] comps = color.getComponents();
                if (comps.length == 3 && comps[0] > 0.95f && comps[1] > 0.95f && comps[2] > 0.95f) {
                    whiteFragments.add("White RGB text '" + unicode + "'");
                } else if (comps.length == 1 && comps[0] > 0.95f) {
                    whiteFragments.add("White Gray text '" + unicode + "'");
                } else if (comps.length == 4 && comps[0] < 0.04f && comps[1] < 0.04f && comps[2] < 0.04f && comps[3] < 0.04f) {
                    whiteFragments.add("White CMYK text '" + unicode + "'");
                }
            }
            super.processTextPosition(text);
        }
    }
}
