package com.example.ollamanpc.ai;

import com.example.ollamanpc.config.ModConfig;
import com.example.ollamanpc.entity.AiNpcEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.Villager;

/**
 * Where the interaction is happening. Closeness matters more to these NPCs when
 * they feel exposed (combat) or when they are somewhere that reads as "home"
 * (indoors, a village) - being touched out in the open is worth far less.
 *
 * Detection is heuristic on purpose: it uses what is cheaply available on the
 * server rather than trying to model the world precisely.
 */
public final class SceneContext {

    public enum Scene {
        COMBAT, VILLAGE, SHELTERED, OUTDOOR
    }

    private static final double COMBAT_RADIUS = 16.0D;
    private static final double VILLAGE_RADIUS = 32.0D;
    private static final int VILLAGE_MIN_VILLAGERS = 2;
    private static final int RECENT_HURT_TICKS = 200;

    public static Scene detect(AiNpcEntity npc, ServerPlayer player) {
        // Combative first: it is the strongest signal and overrides the rest.
        if (isInCombat(npc, player)) {
            return Scene.COMBAT;
        }
        if (isInVillage(npc)) {
            return Scene.VILLAGE;
        }
        // No sky above means a roof, a cave, or anything else that reads as enclosed.
        if (!npc.level().canSeeSky(npc.blockPosition())) {
            return Scene.SHELTERED;
        }
        return Scene.OUTDOOR;
    }

    public static double affinityFor(Scene scene, ModConfig.Snapshot config) {
        return switch (scene) {
            case COMBAT -> config.affinityTouchCombat();
            case VILLAGE -> config.affinityTouchVillage();
            case SHELTERED -> config.affinityTouchSheltered();
            case OUTDOOR -> config.affinityTouchOutdoor();
        };
    }

    public static String describe(Scene scene) {
        return switch (scene) {
            case COMBAT -> "战斗";
            case VILLAGE -> "村庄";
            case SHELTERED -> "室内";
            case OUTDOOR -> "室外";
        };
    }

    private static boolean isInCombat(AiNpcEntity npc, ServerPlayer player) {
        if (player.getLastHurtByMob() != null
                && player.tickCount - player.getLastHurtByMobTimestamp() < RECENT_HURT_TICKS) {
            return true;
        }
        return !npc.level()
                .getEntitiesOfClass(Monster.class, npc.getBoundingBox().inflate(COMBAT_RADIUS))
                .isEmpty();
    }

    private static boolean isInVillage(AiNpcEntity npc) {
        return npc.level()
                .getEntitiesOfClass(Villager.class, npc.getBoundingBox().inflate(VILLAGE_RADIUS))
                .size() >= VILLAGE_MIN_VILLAGERS;
    }

    private SceneContext() {
    }
}
