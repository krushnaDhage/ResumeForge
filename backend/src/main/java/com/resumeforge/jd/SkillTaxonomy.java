package com.resumeforge.jd;

import java.util.*;

/**
 * Deterministic technical skill dictionary, abbreviation resolver, and equivalent terminology registry.
 */
public final class SkillTaxonomy {

    private SkillTaxonomy() {}

    public record SkillDefinition(String canonical, List<String> aliases, String category) {}

    public static final List<SkillDefinition> DEFINITIONS = List.of(
            new SkillDefinition("Java", List.of("java", "java 8", "java 11", "java 17", "java 21", "core java", "jdk"), "Languages"),
            new SkillDefinition("Spring Boot", List.of("spring boot", "springboot", "spring-boot", "spring framework", "spring mvc", "spring data jpa", "spring security", "spring"), "Backend"),
            new SkillDefinition("PostgreSQL", List.of("postgresql", "postgres", "psql", "pg"), "Databases"),
            new SkillDefinition("MySQL", List.of("mysql"), "Databases"),
            new SkillDefinition("SQL", List.of("sql", "rdbms", "relational database", "relational databases"), "Databases"),
            new SkillDefinition("NoSQL", List.of("nosql", "mongodb", "mongo", "dynamodb", "cassandra"), "Databases"),
            new SkillDefinition("Redis", List.of("redis", "in-memory cache", "distributed cache", "caching"), "Databases & Caching"),
            new SkillDefinition("Docker", List.of("docker", "containerization", "containers", "dockerfile"), "DevOps & Cloud"),
            new SkillDefinition("Kubernetes", List.of("kubernetes", "k8s", "helm"), "DevOps & Cloud"),
            new SkillDefinition("AWS", List.of("aws", "amazon web services", "ec2", "s3", "rds", "lambda"), "DevOps & Cloud"),
            new SkillDefinition("GCP", List.of("gcp", "google cloud", "google cloud platform"), "DevOps & Cloud"),
            new SkillDefinition("Azure", List.of("azure", "microsoft azure"), "DevOps & Cloud"),
            new SkillDefinition("JUnit", List.of("junit", "junit 5", "junit5", "mockito", "unit testing", "tdd"), "Testing"),
            new SkillDefinition("REST APIs", List.of("rest", "rest api", "rest apis", "restful", "restful apis", "http apis"), "Backend"),
            new SkillDefinition("Microservices", List.of("microservices", "microservice", "distributed systems", "service-oriented"), "Architecture"),
            new SkillDefinition("Apache Kafka", List.of("kafka", "apache kafka", "message queue", "rabbitmq", "event-driven"), "Messaging"),
            new SkillDefinition("Hibernate / JPA", List.of("hibernate", "jpa", "orm", "spring data jpa"), "Backend"),
            new SkillDefinition("Maven", List.of("maven", "mvn"), "Build Tools"),
            new SkillDefinition("Gradle", List.of("gradle"), "Build Tools"),
            new SkillDefinition("Git", List.of("git", "github", "gitlab", "version control"), "Tools"),
            new SkillDefinition("CI/CD", List.of("ci/cd", "ci cd", "github actions", "jenkins", "continuous integration"), "DevOps & Cloud"),
            new SkillDefinition("React", List.of("react", "reactjs", "react.js", "next.js", "nextjs"), "Frontend"),
            new SkillDefinition("Tailwind CSS", List.of("tailwind", "tailwind css", "tailwindcss", "css"), "Frontend"),
            new SkillDefinition("JavaScript", List.of("javascript", "js", "es6", "ecmascript"), "Languages"),
            new SkillDefinition("TypeScript", List.of("typescript", "ts"), "Languages"),
            new SkillDefinition("Python", List.of("python", "python3", "django", "flask", "fastapi"), "Languages"),
            new SkillDefinition("C++", List.of("c++", "cpp"), "Languages"),
            new SkillDefinition("Data Structures & Algorithms", List.of("dsa", "data structures", "algorithms", "data structures and algorithms", "leetcode", "problem solving"), "CS Fundamentals"),
            new SkillDefinition("Object-Oriented Programming", List.of("oop", "oops", "object-oriented", "object oriented programming", "solid principles", "design patterns"), "CS Fundamentals"),
            new SkillDefinition("Operating Systems", List.of("os", "operating systems", "multithreading", "concurrency"), "CS Fundamentals"),
            new SkillDefinition("DBMS", List.of("dbms", "database management", "acid", "indexing", "transactions"), "CS Fundamentals"),
            new SkillDefinition("Computer Networks", List.of("computer networks", "tcp/ip", "http", "https", "networking"), "CS Fundamentals"),
            new SkillDefinition("Linux", List.of("linux", "unix", "bash", "shell scripting"), "Tools"),
            new SkillDefinition("System Design", List.of("system design", "lld", "hld", "scalability", "load balancing"), "Architecture"),
            new SkillDefinition("GraphQL", List.of("graphql"), "Backend")
    );

    private static final Map<String, String> ALIAS_TO_CANONICAL = buildAliasMap();
    private static final Map<String, Set<String>> CANONICAL_TO_ALIASES = buildCanonicalMap();

    private static Map<String, String> buildAliasMap() {
        Map<String, String> map = new LinkedHashMap<>();
        for (SkillDefinition def : DEFINITIONS) {
            map.put(def.canonical().toLowerCase(Locale.ROOT), def.canonical());
            for (String alias : def.aliases()) {
                map.put(alias.toLowerCase(Locale.ROOT), def.canonical());
            }
        }
        return Collections.unmodifiableMap(map);
    }

    private static Map<String, Set<String>> buildCanonicalMap() {
        Map<String, Set<String>> map = new LinkedHashMap<>();
        for (SkillDefinition def : DEFINITIONS) {
            Set<String> set = new LinkedHashSet<>();
            set.add(def.canonical().toLowerCase(Locale.ROOT));
            def.aliases().forEach(a -> set.add(a.toLowerCase(Locale.ROOT)));
            map.put(def.canonical(), Collections.unmodifiableSet(set));
        }
        return Collections.unmodifiableMap(map);
    }

    public static String normalize(String raw) {
        if (raw == null) return "";
        String key = raw.trim().toLowerCase(Locale.ROOT);
        return ALIAS_TO_CANONICAL.getOrDefault(key, raw.trim());
    }

    public static Set<String> equivalentsFor(String skill) {
        String canonical = normalize(skill);
        Set<String> eq = CANONICAL_TO_ALIASES.get(canonical);
        if (eq != null) return eq;
        return Set.of(skill.toLowerCase(Locale.ROOT));
    }

    public static String categoryFor(String skill) {
        String canonical = normalize(skill);
        return DEFINITIONS.stream()
                .filter(d -> d.canonical().equalsIgnoreCase(canonical))
                .map(SkillDefinition::category)
                .findFirst()
                .orElse("Other");
    }
}
