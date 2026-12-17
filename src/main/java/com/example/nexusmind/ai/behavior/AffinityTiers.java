package com.example.nexusmind.ai.behavior;

/** One-time affinity crossings at 25, 50, and 75. A jump marks every tier it passes. */
public final class AffinityTiers {

    public static final int TIER_25 = 1;
    public static final int TIER_50 = 2;
    public static final int TIER_75 = 4;

    public record Result(int told, int tier) {
    }

    public static Result claim(int told, float affinity) {
        int reached = 0;
        if (affinity >= 25.0F) {
            reached |= TIER_25;
        }
        if (affinity >= 50.0F) {
            reached |= TIER_50;
        }
        if (affinity >= 75.0F) {
            reached |= TIER_75;
        }
        int fresh = reached & ~told;
        if (fresh == 0) {
            return new Result(told, 0);
        }
        int tier = (fresh & TIER_75) != 0 ? 75 : (fresh & TIER_50) != 0 ? 50 : 25;
        return new Result(told | reached, tier);
    }

    private AffinityTiers() {
    }
}
