package com.example.nexusmind.ai.behavior;

import java.util.ArrayList;
import java.util.List;

/** Horizontal cells 2–4 blocks from a player. The world decides which one is safe. */
public final class LandingSpots {

    public static final int MIN_RADIUS = 2;
    public static final int MAX_RADIUS = 4;

    public static List<int[]> candidates(int x, int z) {
        List<int[]> spots = new ArrayList<>();
        for (int radius = MIN_RADIUS; radius <= MAX_RADIUS; radius++) {
            for (int step = 0; step < 8; step++) {
                double angle = step * Math.PI / 4.0D;
                int dx = (int) Math.round(Math.cos(angle) * radius);
                int dz = (int) Math.round(Math.sin(angle) * radius);
                double distance = Math.hypot(dx, dz);
                if (distance < MIN_RADIUS || distance > MAX_RADIUS + 0.5D) {
                    continue;
                }
                spots.add(new int[] {x + dx, z + dz});
            }
        }
        return spots;
    }

    private LandingSpots() {
    }
}
