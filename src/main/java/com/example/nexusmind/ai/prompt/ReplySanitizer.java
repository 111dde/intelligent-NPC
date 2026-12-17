package com.example.nexusmind.ai.prompt;

import java.util.regex.Pattern;

/**
 * Output check: strip stage directions, then cap by reply kind.
 * Prefers cutting at a sentence boundary over a hard mid-sentence chop.
 */
public final class ReplySanitizer {

    public enum Kind {
        /** Normal player dialogue — uses persona maxChars. */
        DIALOGUE,
        /** World-event one-liner — shorter. */
        EVENT,
        /** Fallback canned line — keep as authored when possible. */
        CANNED
    }

    private static final Pattern FULLWIDTH_PARENS = Pattern.compile("（[^）]*）");
    private static final Pattern ASCII_PARENS = Pattern.compile("\\([^)]*\\)");
    private static final int DEFAULT_MAX = 80;
    public static final int EVENT_MAX = 15;

    public static String sanitize(String text) {
        return sanitize(text, DEFAULT_MAX, Kind.DIALOGUE);
    }

    public static String sanitize(String text, int maxChars) {
        return sanitize(text, maxChars, Kind.DIALOGUE);
    }

    public static String sanitize(String text, int maxChars, Kind kind) {
        if (text == null) {
            return "";
        }
        Kind resolved = kind == null ? Kind.DIALOGUE : kind;
        String original = text.trim();
        String stripped = ASCII_PARENS.matcher(
                FULLWIDTH_PARENS.matcher(original).replaceAll("")).replaceAll("");
        stripped = stripped.replace('\n', ' ').replace('\r', ' ').trim();
        if (stripped.isEmpty()) {
            stripped = original.replace('\n', ' ').trim();
        }
        int cap = effectiveCap(maxChars, resolved);
        if (stripped.length() <= cap) {
            return stripped;
        }
        return trimAtSentence(stripped, cap);
    }

    public static int effectiveCap(int requested, Kind kind) {
        int base = Math.max(1, requested <= 0 ? DEFAULT_MAX : requested);
        return switch (kind == null ? Kind.DIALOGUE : kind) {
            case EVENT -> Math.min(base, EVENT_MAX);
            case CANNED, DIALOGUE -> base;
        };
    }

    static String trimAtSentence(String text, int cap) {
        String head = text.substring(0, cap).trim();
        int best = -1;
        for (int i = head.length() - 1; i >= Math.max(0, head.length() / 3); i--) {
            char c = head.charAt(i);
            if (c == '。' || c == '！' || c == '？' || c == '.' || c == '!' || c == '?') {
                best = i;
                break;
            }
        }
        if (best >= 0) {
            return head.substring(0, best + 1).trim();
        }
        return head;
    }

    private ReplySanitizer() {
    }
}
