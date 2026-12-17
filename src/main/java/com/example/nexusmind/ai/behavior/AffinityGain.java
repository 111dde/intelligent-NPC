package com.example.nexusmind.ai.behavior;

import com.example.nexusmind.ai.memory.RoleState;

/** Caps repeated affinity gains from the same action. Negative deltas use the same gate. */
public final class AffinityGain {

    /** 30 seconds between full gains for one action key. */
    public static final int COOLDOWN_TICKS = 20 * 30;

    public record Outcome(double applied, boolean blocked) {
    }

    public static Outcome apply(RoleState state, String action, long gameTime, double requested) {
        if (state == null) {
            return new Outcome(0.0D, true);
        }
        return apply(state.affinityCooldown(), action, gameTime, requested);
    }

    public static Outcome apply(AffinityCooldown cooldown, String action, long gameTime, double requested) {
        if (cooldown == null || action == null || action.isBlank()) {
            return new Outcome(0.0D, true);
        }
        if (!cooldown.canGain(action, gameTime)) {
            return new Outcome(0.0D, true);
        }
        cooldown.mark(action, gameTime, COOLDOWN_TICKS);
        return new Outcome(requested, false);
    }

    private AffinityGain() {
    }
}
