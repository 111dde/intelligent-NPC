package com.example.nexusmind.ai.prompt;

/**
 * Deterministic mood from the current situation. Combat wins, then a still-active
 * cold streak, then absence, then high affinity in safety.
 */
public final class MoodRules {

    public static final float ATTACHED_AFFINITY = 75.0F;

    public static Mood resolve(float affinity, boolean inCombat, boolean leftTooLong,
                               boolean coldActive) {
        if (inCombat) {
            return Mood.COMBAT_ALERT;
        }
        if (coldActive) {
            return Mood.COLD;
        }
        if (leftTooLong) {
            return Mood.UNEASY;
        }
        if (affinity >= ATTACHED_AFFINITY) {
            return Mood.ATTACHED;
        }
        return Mood.CALM;
    }

    private MoodRules() {
    }
}
