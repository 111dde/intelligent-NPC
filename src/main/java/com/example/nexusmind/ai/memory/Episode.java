package com.example.nexusmind.ai.memory;

/**
 * One compressed long-term fact. Plain data so the prompt assembler can stay
 * free of Minecraft types. Writers land in a later week; the format is stable now.
 */
public record Episode(
        String id,
        long createdTick,
        String kind,
        float salience,
        String text,
        String relatedPlayerUuid
) {
    public static final int MAX_TEXT = 40;

    public static String clip(String text) {
        if (text == null) {
            return "";
        }
        String trimmed = text.trim();
        return trimmed.length() > MAX_TEXT ? trimmed.substring(0, MAX_TEXT) : trimmed;
    }
}
