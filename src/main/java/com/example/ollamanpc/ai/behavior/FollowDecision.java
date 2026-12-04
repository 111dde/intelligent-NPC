package com.example.ollamanpc.ai.behavior;

/**
 * Pure follow choice. Pathing keeps her a few blocks away. Teleport covers
 * another dimension, an unloaded chunk, a long gap, or a stuck navigator.
 */
public final class FollowDecision {

    public static final double START_BLOCKS = 5.0D;
    public static final double STOP_BLOCKS = 2.5D;
    public static final int STUCK_SECONDS = 5;

    public enum Action {
        NONE,
        PATH,
        TELEPORT
    }

    public static Action choose(boolean followEnabled, boolean waiting, double affinity, double minAffinity,
                                double distance, boolean sameDimension, boolean loaded,
                                int stuckTicks, int teleportBlocks, boolean alreadyFollowing) {
        if (!followEnabled || waiting || affinity < minAffinity) {
            return Action.NONE;
        }
        int stuckLimit = STUCK_SECONDS * 20;
        boolean stuckTooLong = stuckTicks >= stuckLimit && distance > START_BLOCKS;
        if (!sameDimension || !loaded || distance >= teleportBlocks || stuckTooLong) {
            return Action.TELEPORT;
        }
        double keepInside = alreadyFollowing ? STOP_BLOCKS : START_BLOCKS;
        if (distance > keepInside) {
            return Action.PATH;
        }
        return Action.NONE;
    }

    private FollowDecision() {
    }
}
