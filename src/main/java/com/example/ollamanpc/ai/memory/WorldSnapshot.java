package com.example.ollamanpc.ai.memory;

/**
 * Cheap scene captured once per model request. {@code sceneId} is the stable
 * English key; {@code sceneLabel} is what the model reads.
 */
public record WorldSnapshot(
        String dimension,
        boolean day,
        String weather,
        String biome,
        float npcHealth,
        float npcMaxHealth,
        float playerHealth,
        float playerMaxHealth,
        int playerHunger,
        int nearbyHostiles,
        int nearbyVillagers,
        String playerMainHand,
        String sceneId,
        String sceneLabel
) {
    public static final String SCENE_COMBAT = "combat";
    public static final String SCENE_VILLAGE = "village";
    public static final String SCENE_SHELTERED = "sheltered";
    public static final String SCENE_OUTDOOR = "outdoor";

    public static WorldSnapshot empty() {
        return new WorldSnapshot(
                "unknown", true, "clear", "unknown",
                20.0F, 20.0F, 20.0F, 20.0F, 20,
                0, 0, "", SCENE_OUTDOOR, "室外");
    }

    public boolean inCombat() {
        return SCENE_COMBAT.equals(this.sceneId);
    }
}
