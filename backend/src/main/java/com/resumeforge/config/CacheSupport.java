package com.resumeforge.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Optional Redis-backed cache with deterministic in-memory fallback when Redis is disabled or unreachable.
 */
@Component
public class CacheSupport {

    private static final Logger log = LoggerFactory.getLogger(CacheSupport.class);

    private final StringRedisTemplate redisTemplate;
    private final ResumeForgeProperties properties;
    private final ObjectMapper objectMapper;
    private final Map<String, String> localCache = new ConcurrentHashMap<>();

    public CacheSupport(
            @Autowired(required = false) StringRedisTemplate redisTemplate,
            ResumeForgeProperties properties,
            ObjectMapper objectMapper
    ) {
        this.redisTemplate = redisTemplate;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    public <T> Optional<T> get(String key, Class<T> type) {
        try {
            String raw = null;
            if (isRedisActive()) {
                raw = redisTemplate.opsForValue().get(key);
            }
            if (raw == null) {
                raw = localCache.get(key);
            }
            if (raw == null) {
                return Optional.empty();
            }
            return Optional.of(objectMapper.readValue(raw, type));
        } catch (Exception ex) {
            log.debug("Cache read skipped for key {}: {}", key, ex.getMessage());
            return Optional.empty();
        }
    }

    public void put(String key, Object value) {
        try {
            String json = objectMapper.writeValueAsString(value);
            localCache.put(key, json);
            if (isRedisActive()) {
                int ttl = properties.redis() != null && properties.redis().ttlMinutes() > 0
                        ? properties.redis().ttlMinutes()
                        : 30;
                redisTemplate.opsForValue().set(key, json, Duration.ofMinutes(ttl));
            }
        } catch (Exception ex) {
            log.debug("Cache write skipped for key {}: {}", key, ex.getMessage());
        }
    }

    private boolean isRedisActive() {
        return redisTemplate != null && properties.redis() != null && properties.redis().enabled();
    }
}
