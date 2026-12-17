package com.example.nexusmind.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class ModConfig {

    public static final ModConfigSpec SPEC;

    private static final ModConfigSpec.ConfigValue<String> BASE_URL;
    private static final ModConfigSpec.ConfigValue<String> MODEL;
    private static final ModConfigSpec.ConfigValue<String> SYSTEM_PROMPT;
    private static final ModConfigSpec.IntValue TIMEOUT_SECONDS;
    private static final ModConfigSpec.IntValue MAX_HISTORY_TURNS;
    private static final ModConfigSpec.IntValue SPEECH_TTL_TICKS;

    private static final ModConfigSpec.DoubleValue AFFINITY_INITIAL;
    private static final ModConfigSpec.DoubleValue AFFINITY_PER_MESSAGE;
    private static final ModConfigSpec.DoubleValue AFFINITY_GIFT_LIKED;
    private static final ModConfigSpec.DoubleValue AFFINITY_GIFT_NEUTRAL;
    private static final ModConfigSpec.DoubleValue AFFINITY_GIFT_DISLIKED;
    private static final ModConfigSpec.DoubleValue AFFINITY_TOUCH_OUTDOOR;
    private static final ModConfigSpec.DoubleValue AFFINITY_TOUCH_SHELTERED;
    private static final ModConfigSpec.DoubleValue AFFINITY_TOUCH_VILLAGE;
    private static final ModConfigSpec.DoubleValue AFFINITY_TOUCH_COMBAT;
    private static final ModConfigSpec.DoubleValue AFFINITY_COMPANION_PER_MINUTE;

    private static final ModConfigSpec.DoubleValue MOB_DAMAGE_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue ENVIRONMENT_DAMAGE_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue MIN_HEALTH;

    private static final ModConfigSpec.BooleanValue SPAWN_ON_WORLD_START;
    private static final ModConfigSpec.IntValue SPAWN_OFFSET;

    private static final ModConfigSpec.IntValue PROMPT_MAX_CHARS;
    private static final ModConfigSpec.IntValue MEMORY_MAX_EPISODES;
    private static final ModConfigSpec.IntValue MEMORY_RECALL_K;
    private static final ModConfigSpec.IntValue UNEASY_AFTER_SECONDS;
    private static final ModConfigSpec.IntValue SESSION_IDLE_SECONDS;
    private static final ModConfigSpec.IntValue SESSION_END_DISTANCE;
    private static final ModConfigSpec.BooleanValue RESET_AFFINITY_ON_PERSONA_SWITCH;

    private static final ModConfigSpec.BooleanValue FOLLOW_ENABLED;
    private static final ModConfigSpec.DoubleValue FOLLOW_MIN_AFFINITY;
    private static final ModConfigSpec.IntValue FOLLOW_TELEPORT_BLOCKS;
    private static final ModConfigSpec.DoubleValue FLEE_BELOW_HEALTH;
    private static final ModConfigSpec.BooleanValue EVENTS_ENABLED;
    private static final ModConfigSpec.BooleanValue COMBAT_ASSIST;
    private static final ModConfigSpec.BooleanValue TOOLS_ENABLED;
    private static final ModConfigSpec.IntValue TOOL_COOLDOWN_TICKS;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.comment("Legacy Ollama settings. Still read when config/nexusmind-common.toml",
                        "has not been edited. New installs should use the common [model] block.")
                .push("ollama");
        BASE_URL = builder.comment("Ollama base URL, no trailing slash")
                .define("baseUrl", "http://127.0.0.1:11434");
        MODEL = builder.comment("Model name exactly as shown by 'ollama list'")
                .define("model", "qwen2.5_7B:latest");
        TIMEOUT_SECONDS = builder.comment("Per-request timeout in seconds")
                .defineInRange("timeoutSeconds", 120, 5, 600);
        builder.pop();

        builder.comment("Dialogue settings").push("dialogue");
        SYSTEM_PROMPT = builder.comment("Fallback persona, used only if a persona ships without a prompt")
                .define("systemPrompt",
                        "你是一个 Minecraft 世界里的村民 NPC。只输出你要说的话本身，"
                                + "不要旁白、不要动作描写、不要引号，用中文，不超过 40 字。");
        MAX_HISTORY_TURNS = builder.comment("How many past rounds to send")
                .defineInRange("maxHistoryTurns", 6, 0, 32);
        SPEECH_TTL_TICKS = builder.comment("How long the NPC keeps its current line (ticks)")
                .defineInRange("speechTtlTicks", 200, 20, 12000);
        builder.pop();

        builder.comment("How fast affinity grows. Range is 0.0 - 100.0.",
                        "Tuned slow on purpose: the top tier should take many sessions to reach.")
                .push("affinity");
        AFFINITY_INITIAL = builder.comment("Starting affinity of a freshly spawned NPC")
                .defineInRange("initial", 10.0D, 0.0D, 100.0D);
        AFFINITY_PER_MESSAGE = builder.comment("Per line of dialogue")
                .defineInRange("perMessage", 0.2D, 0.0D, 10.0D);
        AFFINITY_GIFT_LIKED = builder.comment("Gift it likes (flowers)")
                .defineInRange("giftLiked", 1.0D, -100.0D, 100.0D);
        AFFINITY_GIFT_NEUTRAL = builder.comment("Gift it is indifferent to")
                .defineInRange("giftNeutral", 0.5D, -100.0D, 100.0D);
        AFFINITY_GIFT_DISLIKED = builder.comment("Gift it hates (rotten flesh, wither rose)")
                .defineInRange("giftDisliked", -2.0D, -100.0D, 100.0D);
        AFFINITY_TOUCH_OUTDOOR = builder.comment("Touching it out in the open")
                .defineInRange("touchOutdoor", 0.5D, -100.0D, 100.0D);
        AFFINITY_TOUCH_SHELTERED = builder.comment("Touching it under a roof, no sky above")
                .defineInRange("touchSheltered", 1.5D, -100.0D, 100.0D);
        AFFINITY_TOUCH_VILLAGE = builder.comment("Touching it in a village")
                .defineInRange("touchVillage", 1.5D, -100.0D, 100.0D);
        AFFINITY_TOUCH_COMBAT = builder.comment("Touching it while hostiles are nearby")
                .defineInRange("touchCombat", 2.0D, -100.0D, 100.0D);
        AFFINITY_COMPANION_PER_MINUTE = builder
                .comment("Passive gain per minute spent near a player")
                .defineInRange("companionPerMinute", 0.4D, 0.0D, 10.0D);
        builder.pop();

        builder.comment("How the companion takes damage.",
                        "Players can never hurt it; the multipliers scale everything else.")
                .push("protection");
        MOB_DAMAGE_MULTIPLIER = builder
                .comment("Damage from hostile mobs, as a fraction of normal")
                .defineInRange("mobDamageMultiplier", 0.4D, 0.0D, 5.0D);
        ENVIRONMENT_DAMAGE_MULTIPLIER = builder
                .comment("Fall, lava, drowning... still hurts, heavily blunted")
                .defineInRange("environmentDamageMultiplier", 0.15D, 0.0D, 5.0D);
        MIN_HEALTH = builder
                .comment("Health never drops below this. The companion does not die.")
                .defineInRange("minHealth", 1.0D, 0.0D, 20.0D);
        builder.pop();

        builder.comment("Where the companion first appears.").push("spawn");
        SPAWN_ON_WORLD_START = builder
                .comment("Drop her next to the world spawn the first time a world loads.",
                        "She is unique and persistent - this fires once per world.",
                        "Turn off only for debugging; use /nexusmind bring to pull her nearby.")
                .define("spawnOnWorldStart", true);
        SPAWN_OFFSET = builder
                .comment("How many blocks from the world spawn point she shows up")
                .defineInRange("spawnOffset", 4, 0, 64);
        builder.pop();

        builder.comment("How much text is sent to the model. Counted in characters, not tokens.",
                        "0.6.1 uses a partitioned budget inside this total (persona hard-kept).")
                .push("prompt");
        PROMPT_MAX_CHARS = builder
                .comment("Hard cap for system + history. Soft zones share the remainder after persona.")
                .defineInRange("maxChars", 4000, 500, 20000);
        builder.pop();

        builder.comment("Long-term memory and short-lived mood.")
                .push("memory");
        MEMORY_MAX_EPISODES = builder
                .comment("Hard cap on stored episodes. Unused until recall writers land.")
                .defineInRange("maxEpisodes", 64, 1, 256);
        MEMORY_RECALL_K = builder
                .comment("How many episodes to put in the prompt")
                .defineInRange("recallK", 5, 0, 16);
        UNEASY_AFTER_SECONDS = builder
                .comment("Seconds away from the bound player before mood becomes uneasy")
                .defineInRange("uneasyAfterSeconds", 120, 10, 3600);
        SESSION_IDLE_SECONDS = builder
                .comment("Close the session after this many seconds with no input")
                .defineInRange("sessionIdleSeconds", 45, 5, 600);
        SESSION_END_DISTANCE = builder
                .comment("Close the session when the bound player is farther than this")
                .defineInRange("sessionEndDistance", 16, 4, 64);
        RESET_AFFINITY_ON_PERSONA_SWITCH = builder
                .comment("Reset affinity when /nexusmind persona changes the companion")
                .define("resetAffinityOnPersonaSwitch", false);
        builder.pop();

        builder.comment("Near the player she pathfinds. Far away, unloaded, or in another dimension she teleports.")
                .push("follow");
        FOLLOW_ENABLED = builder.comment("Follow the bound player")
                .define("enabled", true);
        FOLLOW_MIN_AFFINITY = builder.comment("Follow only at or above this affinity")
                .defineInRange("minAffinity", 0.0D, 0.0D, 100.0D);
        FOLLOW_TELEPORT_BLOCKS = builder.comment("Teleport when farther than this, instead of pathing across unloaded chunks")
                .defineInRange("teleportBlocks", 32, 8, 128);
        builder.pop();

        builder.comment("Deterministic reactions. They do not call the model.")
                .push("behavior");
        FLEE_BELOW_HEALTH = builder.comment("Step away from danger at or below this health")
                .defineInRange("fleeBelowHealth", 8.0D, 0.0D, 20.0D);
        EVENTS_ENABLED = builder.comment("Spontaneous lines for low health, night, rain, and similar world events")
                .define("eventsEnabled", true);
        COMBAT_ASSIST = builder.comment("When hostiles are nearby she looks, backs away, and may warn. She does not attack.")
                .define("combatAssist", true);
        builder.pop();

        builder.comment("Server tool bus. Other mods register named tools; execution is always validated here.")
                .push("tools");
        TOOLS_ENABLED = builder.comment("When false, tools are ignored and the prompt stays as in 0.8.4")
                .define("enabled", true);
        TOOL_COOLDOWN_TICKS = builder.comment("Ticks between successful uses of the same tool by the bound player")
                .defineInRange("cooldownTicks", 40, 0, 1200);
        builder.pop();

        SPEC = builder.build();
    }

    public static Snapshot snapshot() {
        if (!SPEC.isLoaded()) {
            return fallback();
        }
        return new Snapshot(BASE_URL.get(), MODEL.get(), TIMEOUT_SECONDS.get(),
                MAX_HISTORY_TURNS.get(), SPEECH_TTL_TICKS.get(), SYSTEM_PROMPT.get(),
                AFFINITY_INITIAL.get(), AFFINITY_PER_MESSAGE.get(),
                AFFINITY_GIFT_LIKED.get(), AFFINITY_GIFT_NEUTRAL.get(), AFFINITY_GIFT_DISLIKED.get(),
                AFFINITY_TOUCH_OUTDOOR.get(), AFFINITY_TOUCH_SHELTERED.get(),
                AFFINITY_TOUCH_VILLAGE.get(), AFFINITY_TOUCH_COMBAT.get(),
                AFFINITY_COMPANION_PER_MINUTE.get(),
                MOB_DAMAGE_MULTIPLIER.get(), ENVIRONMENT_DAMAGE_MULTIPLIER.get(), MIN_HEALTH.get(),
                SPAWN_ON_WORLD_START.get(), SPAWN_OFFSET.get(),
                PROMPT_MAX_CHARS.get(), MEMORY_MAX_EPISODES.get(), MEMORY_RECALL_K.get(),
                UNEASY_AFTER_SECONDS.get(), SESSION_IDLE_SECONDS.get(), SESSION_END_DISTANCE.get(),
                RESET_AFFINITY_ON_PERSONA_SWITCH.get(),
                FOLLOW_ENABLED.get(), FOLLOW_MIN_AFFINITY.get(), FOLLOW_TELEPORT_BLOCKS.get(),
                FLEE_BELOW_HEALTH.get(), EVENTS_ENABLED.get(), COMBAT_ASSIST.get(),
                TOOLS_ENABLED.get(), TOOL_COOLDOWN_TICKS.get());
    }

    private static Snapshot fallback() {
        return new Snapshot("http://127.0.0.1:11434", "qwen2.5_7B:latest", 120, 6, 200,
                "你是一个 Minecraft 世界里的村民 NPC。用中文回答，不超过 40 字。",
                10.0D, 0.2D, 1.0D, 0.5D, -2.0D, 0.5D, 1.5D, 1.5D, 2.0D, 0.4D,
                0.4D, 0.15D, 1.0D, true, 4,
                4000, 64, 5, 120, 45, 16, false,
                true, 0.0D, 32, 8.0D, true, true, true, 40);
    }

    public record Snapshot(String baseUrl, String model, int timeoutSeconds,
                           int maxHistoryTurns, int speechTtlTicks, String systemPrompt,
                           double affinityInitial, double affinityPerMessage,
                           double affinityGiftLiked, double affinityGiftNeutral,
                           double affinityGiftDisliked,
                           double affinityTouchOutdoor, double affinityTouchSheltered,
                           double affinityTouchVillage, double affinityTouchCombat,
                           double affinityCompanionPerMinute,
                           double mobDamageMultiplier, double environmentDamageMultiplier,
                           double minHealth,
                           boolean spawnOnWorldStart, int spawnOffset,
                           int promptMaxChars, int memoryMaxEpisodes, int memoryRecallK,
                           int uneasyAfterSeconds, int sessionIdleSeconds, int sessionEndDistance,
                           boolean resetAffinityOnPersonaSwitch,
                           boolean followEnabled, double followMinAffinity, int followTeleportBlocks,
                           double fleeBelowHealth, boolean eventsEnabled, boolean combatAssist,
                           boolean toolsEnabled, int toolCooldownTicks) {
    }

    private ModConfig() {
    }
}
