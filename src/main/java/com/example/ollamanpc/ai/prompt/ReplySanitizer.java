package com.example.ollamanpc.ai.prompt;

import java.util.regex.Pattern;

/** Minimum output check for P0: drop stage directions, then cap length. */
public final class ReplySanitizer {

    private static final Pattern FULLWIDTH_PARENS = Pattern.compile("（[^）]*）");
    private static final Pattern ASCII_PARENS = Pattern.compile("\\([^)]*\\)");
    private static final int DEFAULT_MAX = 80;

    public static String sanitize(String text) {
        return sanitize(text, DEFAULT_MAX);
    }

    public static String sanitize(String text, int maxChars) {
        if (text == null) {
            return "";
        }
        String original = text.trim();
        String stripped = ASCII_PARENS.matcher(
                FULLWIDTH_PARENS.matcher(original).replaceAll("")).replaceAll("");
        stripped = stripped.replace('\n', ' ').replace('\r', ' ').trim();
        if (stripped.isEmpty()) {
            stripped = original.replace('\n', ' ').trim();
        }
        int cap = Math.max(1, maxChars);
        if (stripped.length() > cap) {
            return stripped.substring(0, cap).trim();
        }
        return stripped;
    }

    private ReplySanitizer() {
    }
}
