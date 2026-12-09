package com.example.ollamanpc.ai.behavior;

/**
 * Affinity bands that change behaviour, not only tone.
 * 陌生 0–24 · 熟悉 25–49 · 亲近 50–74 · 信赖 75–100.
 */
public final class RelationStage {

    public enum Id {
        STRANGER,
        FAMILIAR,
        CLOSE,
        TRUSTED
    }

    public static Id of(float affinity) {
        if (affinity >= 75.0F) {
            return Id.TRUSTED;
        }
        if (affinity >= 50.0F) {
            return Id.CLOSE;
        }
        if (affinity >= 25.0F) {
            return Id.FAMILIAR;
        }
        return Id.STRANGER;
    }

    public static String label(Id stage) {
        return switch (stage) {
            case STRANGER -> "陌生";
            case FAMILIAR -> "熟悉";
            case CLOSE -> "亲近";
            case TRUSTED -> "信赖";
        };
    }

    /** Pathing starts when farther than this. */
    public static double followStart(Id stage) {
        return switch (stage) {
            case STRANGER -> 8.0D;
            case FAMILIAR -> 5.0D;
            case CLOSE -> 4.0D;
            case TRUSTED -> 3.5D;
        };
    }

    /** While already following, stop closing inside this. */
    public static double followStop(Id stage) {
        return switch (stage) {
            case STRANGER -> 5.0D;
            case FAMILIAR -> 2.5D;
            case CLOSE -> 2.0D;
            case TRUSTED -> 1.8D;
        };
    }

    public static boolean allowsGreeting(Id stage) {
        return stage != Id.STRANGER;
    }

    public static boolean allowsProactiveCare(Id stage) {
        return stage == Id.CLOSE || stage == Id.TRUSTED;
    }

    public static int greetCooldownTicks(Id stage) {
        return switch (stage) {
            case FAMILIAR -> 20 * 60 * 5;
            case CLOSE -> 20 * 60 * 3;
            case TRUSTED -> 20 * 60 * 2;
            case STRANGER -> Integer.MAX_VALUE;
        };
    }

    private RelationStage() {
    }
}
