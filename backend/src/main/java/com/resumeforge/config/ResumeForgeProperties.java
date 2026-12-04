package com.resumeforge.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "resumeforge")
public record ResumeForgeProperties(
        Cors cors,
        Redis redis,
        Ai ai,
        Latex latex
) {
    public record Cors(List<String> allowedOrigins) {}

    public record Redis(boolean enabled, int ttlMinutes) {}

    public record Ai(boolean enabled, String provider, String baseUrl, String model, String apiKey) {}

    public record Latex(String compiler, int timeoutSeconds) {}
}
