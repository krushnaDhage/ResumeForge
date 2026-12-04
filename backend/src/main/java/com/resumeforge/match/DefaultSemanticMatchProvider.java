package com.resumeforge.match;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.resumeforge.config.ResumeForgeProperties;
import com.resumeforge.jd.JobAnalysisResult;
import com.resumeforge.profile.CandidateProfileData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Deterministic offline token-similarity alignment by default; optionally calls a configured
 * OpenAI-compatible embeddings endpoint when resumeforge.ai.enabled=true and an API key is provided.
 */
@Component
public class DefaultSemanticMatchProvider implements SemanticMatchProvider {

    private static final Logger log = LoggerFactory.getLogger(DefaultSemanticMatchProvider.class);
    private static final Set<String> STOP_WORDS = Set.of(
            "the", "and", "for", "with", "using", "that", "this", "from", "into", "across",
            "build", "built", "developed", "designed", "system", "platform", "application"
    );

    private final ResumeForgeProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public DefaultSemanticMatchProvider(ResumeForgeProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    @Override
    public SemanticScore computeSemanticAlignment(CandidateProfileData profile, JobAnalysisResult job) {
        if (isRemoteAiConfigured()) {
            try {
                return computeWithEmbeddings(profile, job);
            } catch (Exception ex) {
                log.warn("Remote AI semantic matching unavailable ({}); falling back to deterministic offline mode.", ex.getMessage());
            }
        }
        return computeOfflineDeterministic(profile, job);
    }

    private boolean isRemoteAiConfigured() {
        return properties.ai() != null
                && properties.ai().enabled()
                && properties.ai().apiKey() != null
                && !properties.ai().apiKey().isBlank();
    }

    public SemanticScore computeOfflineDeterministic(CandidateProfileData profile, JobAnalysisResult job) {
        Set<String> profileTokens = tokenizeProfile(profile);
        Set<String> jdTokens = new LinkedHashSet<>();
        job.allTechnicalKeywords().forEach(k -> jdTokens.addAll(tokenizeText(k)));
        if (job.jobTitle() != null) jdTokens.addAll(tokenizeText(job.jobTitle()));

        if (jdTokens.isEmpty()) {
            return new SemanticScore(70.0, "OFFLINE_DETERMINISTIC", "No specific domain terms found in job title/keywords; neutral baseline applied.");
        }

        long overlap = jdTokens.stream().filter(profileTokens::contains).count();
        double ratio = (double) overlap / jdTokens.size();
        double score = Math.min(100.0, Math.round(ratio * 1000.0) / 10.0);

        return new SemanticScore(
                score,
                "OFFLINE_DETERMINISTIC",
                String.format("Deterministic lexical overlap between candidate projects/skills and JD terms: %d/%d domain tokens matched (%.1f%%).",
                        overlap, jdTokens.size(), score)
        );
    }

    private SemanticScore computeWithEmbeddings(CandidateProfileData profile, JobAnalysisResult job) throws Exception {
        String profileSummary = buildProfileText(profile);
        String jdSummary = job.jobTitle() + " " + String.join(", ", job.allTechnicalKeywords());

        String baseUrl = properties.ai().baseUrl().replaceAll("/+$", "");
        String payload = objectMapper.writeValueAsString(Map.of(
                "model", "text-embedding-3-small",
                "input", List.of(profileSummary, jdSummary)
        ));

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/embeddings"))
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + properties.ai().apiKey())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload))
                .build();

        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            throw new IllegalStateException("HTTP " + resp.statusCode());
        }

        JsonNode root = objectMapper.readTree(resp.body());
        JsonNode data = root.path("data");
        double[] v1 = toDoubleArray(data.get(0).path("embedding"));
        double[] v2 = toDoubleArray(data.get(1).path("embedding"));
        double cosine = cosineSimilarity(v1, v2);
        double pct = Math.max(0.0, Math.min(100.0, Math.round(cosine * 1000.0) / 10.0));

        return new SemanticScore(
                pct,
                "AI_EMBEDDING (" + properties.ai().provider() + ")",
                String.format("Cosine similarity between verified profile text and JD keywords: %.1f%%.", pct)
        );
    }

    private double[] toDoubleArray(JsonNode node) {
        double[] arr = new double[node.size()];
        for (int i = 0; i < node.size(); i++) {
            arr[i] = node.get(i).asDouble();
        }
        return arr;
    }

    private double cosineSimilarity(double[] a, double[] b) {
        if (a.length == 0 || a.length != b.length) return 0.0;
        double dot = 0, normA = 0, normB = 0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        return (normA == 0 || normB == 0) ? 0.0 : dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    private String buildProfileText(CandidateProfileData p) {
        StringBuilder sb = new StringBuilder();
        p.skills().forEach(s -> sb.append(s.name()).append(' '));
        p.projects().forEach(pr -> {
            sb.append(pr.name()).append(' ').append(pr.summary()).append(' ');
            pr.techStack().forEach(t -> sb.append(t).append(' '));
            pr.bullets().forEach(b -> sb.append(b).append(' '));
        });
        p.experience().forEach(e -> {
            sb.append(e.role()).append(' ');
            e.bullets().forEach(b -> sb.append(b).append(' '));
        });
        return sb.toString();
    }

    private Set<String> tokenizeProfile(CandidateProfileData p) {
        return tokenizeText(buildProfileText(p));
    }

    private Set<String> tokenizeText(String text) {
        if (text == null || text.isBlank()) return Set.of();
        return Arrays.stream(text.toLowerCase(Locale.ROOT).split("[^a-z0-9+#.]+"))
                .filter(t -> t.length() >= 2 && !STOP_WORDS.contains(t))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }
}
