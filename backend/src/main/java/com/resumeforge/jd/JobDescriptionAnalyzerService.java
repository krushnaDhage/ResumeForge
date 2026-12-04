package com.resumeforge.jd;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.resumeforge.config.CacheSupport;
import com.resumeforge.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class JobDescriptionAnalyzerService {

    private static final Pattern CGPA_REQ = Pattern.compile("(?:cgpa|gpa)\\s*(?:of|>=|>|:|\\s)*\\s*(\\d(?:\\.\\d{1,2})?)", Pattern.CASE_INSENSITIVE);
    private static final Pattern PCT_REQ = Pattern.compile("(\\d{2}(?:\\.\\d{1,2})?)\\s*%");
    private static final Pattern GRAD_YEAR = Pattern.compile("\\b(202[4-9]|2030)\\b");
    private static final Pattern EXP_RANGE = Pattern.compile("(\\d+)\\s*(?:-|to)\\s*(\\d+)\\s*\\+?\\s*(?:years?|yrs?)", Pattern.CASE_INSENSITIVE);
    private static final Pattern EXP_PLUS = Pattern.compile("(\\d+)\\s*\\+?\\s*(?:years?|yrs?)\\s+(?:of\\s+)?experience", Pattern.CASE_INSENSITIVE);

    private final JobDescriptionRepository repository;
    private final ObjectMapper objectMapper;
    private final CacheSupport cacheSupport;

    public JobDescriptionAnalyzerService(
            JobDescriptionRepository repository,
            ObjectMapper objectMapper,
            CacheSupport cacheSupport
    ) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.cacheSupport = cacheSupport;
    }

    @Transactional
    public StoredJobDescription analyzeAndSave(String companyName, String jobTitle, String rawText) {
        String hash = sha256(companyName + "|" + jobTitle + "|" + rawText);
        String cacheKey = "jd:" + hash;

        JobAnalysisResult analysis = cacheSupport.get(cacheKey, JobAnalysisResult.class)
                .orElseGet(() -> {
                    JobAnalysisResult computed = analyzeDeterministic(companyName, jobTitle, rawText);
                    cacheSupport.put(cacheKey, computed);
                    return computed;
                });

        JobDescription entity = new JobDescription();
        entity.setCompanyName(companyName.trim());
        entity.setJobTitle(jobTitle.trim());
        entity.setRawText(rawText.trim());
        entity.setContentHash(hash);
        entity.setAnalysisJson(writeJson(analysis));
        JobDescription saved = repository.save(entity);
        return toStored(saved, analysis);
    }

    public JobAnalysisResult analyzeDeterministic(String companyName, String jobTitle, String rawText) {
        String normalizedText = rawText == null ? "" : rawText.replace("\r\n", "\n");
        String[] lines = normalizedText.split("\n");

        List<String> requiredLines = new ArrayList<>();
        List<String> preferredLines = new ArrayList<>();
        boolean inPreferredSection = false;

        for (String rawLine : lines) {
            String line = rawLine.trim();
            if (line.isEmpty()) continue;
            String lower = line.toLowerCase(Locale.ROOT);

            if (isPreferredHeader(lower)) {
                inPreferredSection = true;
                preferredLines.add(line);
                continue;
            }
            if (isRequiredHeader(lower)) {
                inPreferredSection = false;
                requiredLines.add(line);
                continue;
            }

            if (inPreferredSection || containsInlinePreferredCue(lower)) {
                preferredLines.add(line);
            } else {
                requiredLines.add(line);
            }
        }

        String requiredChunk = String.join("\n", requiredLines);
        String preferredChunk = String.join("\n", preferredLines);

        Map<String, String> detectedAbbreviations = new LinkedHashMap<>();
        Set<String> requiredSkills = extractSkillsFromChunk(requiredChunk, detectedAbbreviations);
        Set<String> preferredSkills = extractSkillsFromChunk(preferredChunk, detectedAbbreviations);

        // Ensure a skill classified as required isn't duplicated in preferred
        preferredSkills.removeAll(requiredSkills);

        // Also scan title for role-defining skills (e.g., "Java Backend Engineer")
        Set<String> titleSkills = extractSkillsFromChunk(jobTitle, detectedAbbreviations);
        requiredSkills.addAll(titleSkills);
        preferredSkills.removeAll(requiredSkills);

        Set<String> allKeywords = new LinkedHashSet<>(requiredSkills);
        allKeywords.addAll(preferredSkills);

        JobAnalysisResult.EducationRequirement eduReq = extractEducationRequirement(normalizedText);
        List<String> gradYears = extractGraduationYears(normalizedText);
        JobAnalysisResult.ExperienceRequirement expReq = extractExperienceRequirement(jobTitle, normalizedText);
        List<String> eligibilityCriteria = buildEligibilityCriteria(eduReq, gradYears, expReq, normalizedText);
        String inferredTrack = inferTrack(jobTitle, allKeywords);

        return new JobAnalysisResult(
                companyName,
                jobTitle,
                List.copyOf(requiredSkills),
                List.copyOf(preferredSkills),
                List.copyOf(allKeywords),
                detectedAbbreviations,
                eduReq,
                gradYears,
                expReq,
                eligibilityCriteria,
                inferredTrack
        );
    }

    @Transactional(readOnly = true)
    public List<StoredJobDescription> listAll() {
        return repository.findAllByOrderByCreatedAtDesc().stream()
                .map(e -> toStored(e, readJson(e.getAnalysisJson())))
                .toList();
    }

    @Transactional(readOnly = true)
    public StoredJobDescription getById(Long id) {
        JobDescription entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job description not found: " + id));
        return toStored(entity, readJson(entity.getAnalysisJson()));
    }

    private Set<String> extractSkillsFromChunk(String chunk, Map<String, String> abbrOut) {
        if (chunk == null || chunk.isBlank()) return new LinkedHashSet<>();
        String lower = chunk.toLowerCase(Locale.ROOT);
        Set<String> found = new LinkedHashSet<>();

        for (SkillTaxonomy.SkillDefinition def : SkillTaxonomy.DEFINITIONS) {
            for (String alias : def.aliases()) {
                if (containsToken(lower, alias)) {
                    found.add(def.canonical());
                    if (!alias.equalsIgnoreCase(def.canonical())) {
                        abbrOut.putIfAbsent(alias.toUpperCase(Locale.ROOT), def.canonical());
                    }
                    break;
                }
            }
        }
        return found;
    }

    private boolean containsToken(String text, String token) {
        String escaped = Pattern.quote(token.toLowerCase(Locale.ROOT));
        // Allow special symbols like c++, ci/cd, node.js without breaking word boundary
        Pattern p = Pattern.compile("(?<![a-z0-9_])" + escaped + "(?![a-z0-9_])");
        return p.matcher(text).find();
    }

    private boolean isPreferredHeader(String lower) {
        return lower.length() <= 60 && (
                lower.contains("preferred") || lower.contains("nice to have")
                        || lower.contains("good to have") || lower.contains("bonus")
                        || lower.contains("desired qualifications") || lower.contains("plus:")
        );
    }

    private boolean isRequiredHeader(String lower) {
        return lower.length() <= 60 && (
                lower.contains("required") || lower.contains("must have")
                        || lower.contains("minimum qualifications") || lower.contains("basic qualifications")
                        || lower.contains("responsibilities") || lower.contains("what you will do")
        );
    }

    private boolean containsInlinePreferredCue(String lower) {
        return lower.contains("(preferred)") || lower.contains("nice to have")
                || lower.contains("good to have") || lower.contains("is a plus")
                || lower.contains("bonus if");
    }

    private JobAnalysisResult.EducationRequirement extractEducationRequirement(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        List<String> degrees = new ArrayList<>();
        if (lower.contains("b.tech") || lower.contains("btech")) degrees.add("B.Tech");
        if (lower.contains("b.e") || lower.contains("b.e.")) degrees.add("B.E.");
        if (lower.contains("bachelor")) degrees.add("Bachelor's Degree");
        if (lower.contains("m.tech") || lower.contains("master")) degrees.add("M.Tech / Master's");

        List<String> branches = new ArrayList<>();
        if (lower.contains("computer science") || containsToken(lower, "cs") || containsToken(lower, "cse")) {
            branches.add("Computer Science");
        }
        if (lower.contains("information technology") || containsToken(lower, "it")) {
            branches.add("Information Technology");
        }
        if (lower.contains("software engineering")) branches.add("Software Engineering");

        Double minCgpa = null;
        Matcher cgpaMatcher = CGPA_REQ.matcher(text);
        if (cgpaMatcher.find()) {
            minCgpa = Double.parseDouble(cgpaMatcher.group(1));
        }

        Double minPct = null;
        Matcher pctMatcher = PCT_REQ.matcher(text);
        if (pctMatcher.find()) {
            double val = Double.parseDouble(pctMatcher.group(1));
            if (val >= 40.0 && val <= 100.0) {
                minPct = val;
            }
        }

        return new JobAnalysisResult.EducationRequirement(degrees, branches, minCgpa, minPct);
    }

    private List<String> extractGraduationYears(String text) {
        Set<String> years = new LinkedHashSet<>();
        for (String line : text.split("\n")) {
            String lower = line.toLowerCase(Locale.ROOT);
            if (lower.contains("graduat") || lower.contains("batch") || lower.contains("class of")
                    || lower.contains("passout") || lower.contains("pass-out") || lower.contains("pursuing")) {
                Matcher m = GRAD_YEAR.matcher(line);
                while (m.find()) {
                    years.add(m.group(1));
                }
            }
        }
        return List.copyOf(years);
    }

    private JobAnalysisResult.ExperienceRequirement extractExperienceRequirement(String title, String text) {
        String lower = (title + "\n" + text).toLowerCase(Locale.ROOT);
        boolean internOrFresher = lower.contains("intern") || lower.contains("fresher")
                || lower.contains("new grad") || lower.contains("entry level") || lower.contains("entry-level")
                || lower.contains("0-1 year") || lower.contains("0-2 year") || lower.contains("2028");

        Matcher range = EXP_RANGE.matcher(text);
        if (range.find()) {
            int min = Integer.parseInt(range.group(1));
            int max = Integer.parseInt(range.group(2));
            return new JobAnalysisResult.ExperienceRequirement(min, max, min == 0 || internOrFresher, range.group(0));
        }

        Matcher plus = EXP_PLUS.matcher(text);
        if (plus.find()) {
            int min = Integer.parseInt(plus.group(1));
            return new JobAnalysisResult.ExperienceRequirement(min, min + 2, min == 0 || internOrFresher, plus.group(0));
        }

        return new JobAnalysisResult.ExperienceRequirement(0, internOrFresher ? 1 : 0, internOrFresher,
                internOrFresher ? "Internship / Entry-level" : "Not explicitly specified");
    }

    private List<String> buildEligibilityCriteria(
            JobAnalysisResult.EducationRequirement edu,
            List<String> gradYears,
            JobAnalysisResult.ExperienceRequirement exp,
            String text
    ) {
        List<String> criteria = new ArrayList<>();
        if (!edu.acceptedDegrees().isEmpty()) {
            criteria.add("Degree: " + String.join(", ", edu.acceptedDegrees()));
        }
        if (!edu.acceptedBranches().isEmpty()) {
            criteria.add("Branches: " + String.join(", ", edu.acceptedBranches()));
        }
        if (edu.minimumCgpa() != null) {
            criteria.add("Minimum CGPA: " + edu.minimumCgpa());
        }
        if (edu.minimumPercentage() != null) {
            criteria.add("Minimum Percentage: " + edu.minimumPercentage() + "%");
        }
        if (!gradYears.isEmpty()) {
            criteria.add("Target Graduation Batch: " + String.join(", ", gradYears));
        }
        criteria.add("Experience: " + exp.rawPhrase());
        String lower = text.toLowerCase(Locale.ROOT);
        if (lower.contains("no active backlog") || lower.contains("no backlogs")) {
            criteria.add("No active academic backlogs");
        }
        return criteria;
    }

    private String inferTrack(String title, Set<String> keywords) {
        String lower = title != null ? title.toLowerCase(Locale.ROOT) : "";
        if (lower.contains("intern")) return "INTERNSHIP";
        if (lower.contains("full stack") || lower.contains("fullstack")) return "FULL_STACK";
        if (lower.contains("java") || lower.contains("backend") || keywords.contains("Spring Boot")) return "JAVA_BACKEND";
        return "SDE";
    }

    private String writeJson(JobAnalysisResult analysis) {
        try {
            return objectMapper.writeValueAsString(analysis);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize JD analysis", ex);
        }
    }

    private JobAnalysisResult readJson(String json) {
        try {
            return objectMapper.readValue(json, JobAnalysisResult.class);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to deserialize JD analysis", ex);
        }
    }

    private String sha256(String input) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            return Integer.toHexString(input.hashCode());
        }
    }

    private StoredJobDescription toStored(JobDescription entity, JobAnalysisResult analysis) {
        return new StoredJobDescription(
                entity.getId(),
                entity.getCompanyName(),
                entity.getJobTitle(),
                entity.getRawText(),
                analysis,
                entity.getCreatedAt()
        );
    }

    public record StoredJobDescription(
            Long id,
            String companyName,
            String jobTitle,
            String rawText,
            JobAnalysisResult analysis,
            Instant createdAt
    ) {}
}
