package com.example.nexusmind.ai.behavior;

/** Pure rules for sit / wander / rest. Goals only supply the world numbers. */
public final class IdleBehavior {

    public static final double WANDER_RADIUS = 6.0D;
    public static final double PLAYER_NEAR = 10.0D;
    public static final double PLAYER_STILL = 0.05D;
    public static final int STILL_SECONDS = 8;

    public static boolean canWander(boolean blocked, boolean followEnabled, double distanceToPlayer,
                                    double playerSpeed, int playerStillTicks) {
        if (blocked || !followEnabled) {
            return false;
        }
        if (distanceToPlayer > PLAYER_NEAR) {
            return false;
        }
        return playerSpeed <= PLAYER_STILL && playerStillTicks >= STILL_SECONDS * 20;
    }

    /** Night anywhere safe, or daytime when sheltered (no open sky). */
    public static boolean canRest(boolean blocked, boolean day, boolean sheltered, int nearbyHostiles) {
        if (blocked || nearbyHostiles > 0) {
            return false;
        }
        return !day || sheltered;
    }

    public static boolean dailyBlocked(boolean panelOpen, boolean orderedWait, boolean orderedSit,
                                       boolean orderedGoHome, boolean fleeing) {
        return panelOpen || orderedWait || orderedSit || orderedGoHome || fleeing;
    }

    private IdleBehavior() {
    }
}
