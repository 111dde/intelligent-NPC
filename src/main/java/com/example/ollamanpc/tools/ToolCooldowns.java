package com.example.ollamanpc.tools;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Per player + tool last-success tick. */
public final class ToolCooldowns {

    private static final Map<String, Long> LAST = new ConcurrentHashMap<>();

    public static long lastUsed(UUID playerId, String toolId) {
        if (playerId == null || toolId == null) {
            return 0L;
        }
        return LAST.getOrDefault(key(playerId, toolId), 0L);
    }

    public static void mark(UUID playerId, String toolId, long tick) {
        if (playerId == null || toolId == null) {
            return;
        }
        LAST.put(key(playerId, toolId), tick);
    }

    public static void clear() {
        LAST.clear();
    }

    private static String key(UUID playerId, String toolId) {
        return playerId + ":" + toolId.toLowerCase();
    }

    private ToolCooldowns() {
    }
}
