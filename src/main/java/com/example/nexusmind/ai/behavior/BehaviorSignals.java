package com.example.nexusmind.ai.behavior;

/** Edge detectors so a world event fires once per change, not every tick. */
public final class BehaviorSignals {

    public static final float LOW_HEALTH = 6.0F;

    public static final int LOW_HEALTH_TICKS = 20 * 120;
    public static final int KILL_TICKS = 20 * 60;
    public static final int NIGHT_TICKS = 20 * 300;
    public static final int RAIN_TICKS = 20 * 600;
    public static final int HURT_TICKS = 20 * 60;
    public static final int RESPAWN_TICKS = 20 * 120;
    public static final int DIMENSION_TICKS = 20 * 60;

    public static boolean healthDropped(boolean wasLow, float health) {
        return !wasLow && health > 0.0F && health < LOW_HEALTH;
    }

    public static boolean enteredNight(boolean wasNight, boolean isNight, boolean sleptThrough) {
        return !sleptThrough && !wasNight && isNight;
    }

    public static boolean rainStarted(boolean wasRaining, boolean raining) {
        return !wasRaining && raining;
    }

    public static boolean cooledDown(long now, long nextAllowed) {
        return now >= nextAllowed;
    }

    private BehaviorSignals() {
    }
}
