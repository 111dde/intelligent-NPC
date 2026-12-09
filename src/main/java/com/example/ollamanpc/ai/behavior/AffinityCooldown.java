package com.example.ollamanpc.ai.behavior;

import java.util.HashMap;
import java.util.Map;

/** Pure per-action affinity cooldown. No Minecraft types. */
public final class AffinityCooldown {

    private final Map<String, Long> nextTick = new HashMap<>();

    public boolean canGain(String action, long gameTime) {
        if (action == null || action.isBlank()) {
            return false;
        }
        Long next = this.nextTick.get(action);
        return next == null || gameTime >= next;
    }

    public void mark(String action, long gameTime, int cooldownTicks) {
        if (action == null || action.isBlank()) {
            return;
        }
        this.nextTick.put(action, gameTime + Math.max(1, cooldownTicks));
    }

    public Map<String, Long> snapshot() {
        return Map.copyOf(this.nextTick);
    }

    public void load(Map<String, Long> values) {
        this.nextTick.clear();
        if (values == null) {
            return;
        }
        for (Map.Entry<String, Long> entry : values.entrySet()) {
            if (entry.getKey() != null && !entry.getKey().isBlank() && entry.getValue() != null) {
                this.nextTick.put(entry.getKey(), entry.getValue());
            }
        }
    }
}
