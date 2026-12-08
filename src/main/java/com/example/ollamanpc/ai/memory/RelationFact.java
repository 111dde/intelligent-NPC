package com.example.ollamanpc.ai.memory;

import java.util.UUID;

/**
 * A stable fact about the bound player. Only rule-written entries with a
 * known source are kept. Model output is never a source.
 */
public record RelationFact(
        String id,
        long createdTick,
        String source,
        float confidence,
        String text,
        String playerUuid
) {
    public static final float CONFIRMED = 1.0F;
    public static final String SOURCE_MODEL = "model";
    public static final String SOURCE_GIFT = "gift";
    public static final String SOURCE_RULE = "rule";

    /** @return null when the source is the model, or the text is empty */
    public static RelationFact confirmed(long createdTick, String source, String text, String playerUuid) {
        if (source == null || source.isBlank() || SOURCE_MODEL.equals(source)) {
            return null;
        }
        String clipped = Episode.clip(text);
        if (clipped.isBlank()) {
            return null;
        }
        return new RelationFact(
                UUID.randomUUID().toString(),
                createdTick,
                source,
                CONFIRMED,
                clipped,
                playerUuid == null ? "" : playerUuid);
    }
}
