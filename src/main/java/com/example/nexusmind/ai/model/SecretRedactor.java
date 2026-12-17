package com.example.nexusmind.ai.model;

public final class SecretRedactor {

    public static String redact(String text, String secret) {
        if (text == null || text.isEmpty() || secret == null || secret.isBlank()) {
            return text == null ? "" : text;
        }
        return text.replace(secret, "***");
    }

    public static String truncate(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() <= max ? text : text.substring(0, max);
    }

    private SecretRedactor() {
    }
}
