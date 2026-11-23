package com.example.ollamanpc.ai.model;

/** The first local-model call may wait longer than the normal reply timeout. */
public final class ColdStart {

    private static volatile boolean warmed;

    public static boolean allowLong() {
        return !warmed;
    }

    public static void markWarmed() {
        warmed = true;
    }

    public static void reset() {
        warmed = false;
    }

    private ColdStart() {
    }
}
