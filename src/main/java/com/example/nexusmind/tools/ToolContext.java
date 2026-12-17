package com.example.nexusmind.tools;

/**
 * Facts the gate and tools may read. No Minecraft types, so unit tests can
 * drive the whitelist without a world.
 */
public record ToolContext(
        boolean toolsEnabled,
        boolean boundPlayer,
        boolean spectator,
        double distance,
        double maxDistance,
        long nowTick,
        long lastUsedTick,
        int cooldownTicks,
        String sceneLabel,
        boolean day,
        String weather,
        String biome,
        String dimension
) {
    public ToolContext {
        maxDistance = maxDistance <= 0 ? 10.0D : maxDistance;
        cooldownTicks = Math.max(0, cooldownTicks);
        sceneLabel = sceneLabel == null ? "" : sceneLabel;
        weather = weather == null ? "" : weather;
        biome = biome == null ? "" : biome;
        dimension = dimension == null ? "" : dimension;
    }
}
