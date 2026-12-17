package com.example.nexusmind.ai.prompt;

/**
 * Partitioned character budget inside {@code prompt.maxChars}.
 * Persona/rules are hard-kept; other zones share the remainder.
 */
public final class PromptBudget {

    /** Share of the leftover after persona+rules for each soft zone. */
    public static final float SNAPSHOT = 0.22F;
    public static final float KNOWN = 0.18F;
    public static final float EPISODIC = 0.28F;
    public static final float HISTORY = 0.32F;

    /** How many trailing history messages are pinned against early drops. */
    public static final int PINNED_MESSAGES = 2;

    public record Caps(int total, int snapshot, int known, int episodic, int history) {
        public Caps {
            total = Math.max(1, total);
            snapshot = Math.max(0, snapshot);
            known = Math.max(0, known);
            episodic = Math.max(0, episodic);
            history = Math.max(0, history);
        }
    }

    /**
     * Soft-zone caps from the leftover after the hard persona block.
     * Leftover may be zero when the persona alone fills most of the total.
     */
    public static Caps softCaps(int total, int personaChars) {
        int leftover = Math.max(0, total - Math.max(0, personaChars));
        return new Caps(
                total,
                share(leftover, SNAPSHOT),
                share(leftover, KNOWN),
                share(leftover, EPISODIC),
                share(leftover, HISTORY));
    }

    private static int share(int leftover, float ratio) {
        if (leftover <= 0) {
            return 0;
        }
        return Math.max(1, Math.round(leftover * ratio));
    }

    private PromptBudget() {
    }
}
