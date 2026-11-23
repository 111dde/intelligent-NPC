package com.example.ollamanpc.ai.memory;

import com.example.ollamanpc.ai.SceneContext;
import com.example.ollamanpc.entity.AiNpcEntity;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

/**
 * Collects a {@link WorldSnapshot} from the live world. Call only when a model
 * request is about to be sent — never every tick.
 */
public final class WorldSnapshots {

    private static final double HOSTILE_RADIUS = 16.0D;
    private static final double VILLAGE_RADIUS = 32.0D;

    public static WorldSnapshot capture(AiNpcEntity npc, ServerPlayer player) {
        Level level = npc.level();
        SceneContext.Scene scene = SceneContext.detect(npc, player);
        ItemStack held = player.getMainHandItem();
        String weather = level.isThundering() ? "thunder" : level.isRaining() ? "rain" : "clear";
        return new WorldSnapshot(
                level.dimension().location().toString(),
                level.isDay(),
                weather,
                biomeId(level, npc),
                npc.getHealth(),
                npc.getMaxHealth(),
                player.getHealth(),
                player.getMaxHealth(),
                player.getFoodData().getFoodLevel(),
                nearbyHostiles(npc),
                nearbyVillagers(npc),
                held.isEmpty() ? "" : held.getHoverName().getString(),
                sceneId(scene),
                SceneContext.describe(scene));
    }

    private static String biomeId(Level level, AiNpcEntity npc) {
        Holder<Biome> biome = level.getBiome(npc.blockPosition());
        return biome.unwrapKey()
                .map(key -> key.location().toString())
                .orElse("unknown");
    }

    private static int nearbyHostiles(AiNpcEntity npc) {
        return npc.level()
                .getEntitiesOfClass(Monster.class, npc.getBoundingBox().inflate(HOSTILE_RADIUS))
                .size();
    }

    private static int nearbyVillagers(AiNpcEntity npc) {
        return npc.level()
                .getEntitiesOfClass(Villager.class, npc.getBoundingBox().inflate(VILLAGE_RADIUS))
                .size();
    }

    private static String sceneId(SceneContext.Scene scene) {
        return switch (scene) {
            case COMBAT -> WorldSnapshot.SCENE_COMBAT;
            case VILLAGE -> WorldSnapshot.SCENE_VILLAGE;
            case SHELTERED -> WorldSnapshot.SCENE_SHELTERED;
            case OUTDOOR -> WorldSnapshot.SCENE_OUTDOOR;
        };
    }

    private WorldSnapshots() {
    }
}
