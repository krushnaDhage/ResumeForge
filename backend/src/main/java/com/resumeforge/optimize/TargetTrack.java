package com.resumeforge.optimize;

public enum TargetTrack {
    JAVA_BACKEND("Java Backend Developer"),
    SDE("Software Development Engineer"),
    FULL_STACK("Full Stack Developer"),
    INTERNSHIP("Software Engineering Intern");

    private final String displayLabel;

    TargetTrack(String displayLabel) {
        this.displayLabel = displayLabel;
    }

    public String getDisplayLabel() {
        return displayLabel;
    }

    public static TargetTrack fromStringOrDefault(String value, TargetTrack fallback) {
        if (value == null || value.isBlank()) return fallback;
        try {
            return TargetTrack.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return fallback;
        }
    }
}
