package com.example.nexusmind.ai.prompt;

import java.util.regex.Pattern;

/** Rejects a model line that is stage direction rather than something she would say. */
public final class ReplyCheck {

    private static final Pattern FULLWIDTH_PARENS = Pattern.compile("（[^）]*）");
    private static final Pattern ASCII_PARENS = Pattern.compile("\\([^)]*\\)");

    public static boolean speech(String raw) {
        if (raw == null || raw.isBlank()) {
            return false;
        }
        String trimmed = raw.trim();
        if (wrapped(trimmed, '*') || wrapped(trimmed, '＊')) {
            return false;
        }
        if (trimmed.startsWith("【") && trimmed.endsWith("】")) {
            return false;
        }
        return !withoutParentheticals(trimmed).isBlank();
    }

    private static boolean wrapped(String text, char mark) {
        return text.length() >= 2 && text.charAt(0) == mark && text.charAt(text.length() - 1) == mark;
    }

    private static String withoutParentheticals(String text) {
        String stripped = ASCII_PARENS.matcher(FULLWIDTH_PARENS.matcher(text).replaceAll("")).replaceAll("");
        return stripped.replace('\n', ' ').replace('\r', ' ').trim();
    }

    private ReplyCheck() {
    }
}
