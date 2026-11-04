package com.example.ollamanpc.world;

import com.example.ollamanpc.OllamaNpcMod;
import com.example.ollamanpc.config.ModConfig;
import com.example.ollamanpc.entity.AiNpcEntity;
import com.example.ollamanpc.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Places the companion near the world spawn the first time a world is loaded,
 * so she is found rather than summoned. Which world she belongs to is tracked
 * by {@link CompanionData}.
 * <p>
 * The decision is deliberately <em>not</em> made in {@code ServerStartedEvent}.
 * At that point the level reports zero loaded entities - entity sections only
 * fill in once the server starts ticking - so an existence check there always
 * comes back empty and cheerfully spawns a second companion in a world that
 * already has one. Instead the check waits for a player and a moment of
 * settling, by which time the chunks that could hold an existing companion are
 * really in memory.
 */
@EventBusSubscriber(modid = OllamaNpcMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class CompanionSpawner {

    private static final String DATA_NAME = "ollamanpc_companion";

    /** Candidate directions tried at each radius. */
    private static final int DIRECTIONS = 8;

    /** How far above the height hint to keep looking for a gap she fits in. */
    private static final int VERTICAL_SEARCH = 6;

    /** Ticks to let chunk loading finish once a player is present. */
    private static final int SETTLE_TICKS = 20;

    /** If nobody logs in, decide anyway - nobody is around to be duplicated for. */
    private static final int FALLBACK_TICKS = 20 * 20;

    /** Chunk radius around each player pulled in before looking for a companion. */
    private static final int PLAYER_CHUNK_RADIUS = 2;

    private static boolean armed;
    private static boolean settled = true;
    private static int countdown;

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        settled = false;
        arm(FALLBACK_TICKS);
        if (!event.getServer().getPlayerList().getPlayers().isEmpty()) {
            arm(SETTLE_TICKS);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        // A player arriving means the chunks around them are about to load.
        arm(SETTLE_TICKS);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!armed) {
            return;
        }
        if (countdown-- > 0) {
            return;
        }
        armed = false;
        settled = true;
        settle(event.getServer());
    }

    /** Arms the countdown, or shortens a running one - whichever fires first wins. */
    private static void arm(int ticks) {
        if (settled) {
            return;
        }
        if (!ModConfig.snapshot().spawnOnWorldStart()) {
            settled = true;
            return;
        }
        countdown = armed ? Math.min(countdown, ticks) : ticks;
        armed = true;
    }

    /**
     * True once this world has its companion: either recorded as placed, or
     * actually standing in a loaded chunk - the second case covers worlds that
     * predate this feature and were populated by hand.
     * <p>
     * The record alone is enough because she never despawns and cannot die, so
     * "placed once" means "still out there somewhere", loaded or not.
     */
    public static boolean hasCompanion(MinecraftServer server) {
        return data(server.overworld()).hasSpawned() || findExisting(server) != null;
    }

    private static CompanionData data(ServerLevel overworld) {
        return overworld.getDataStorage().computeIfAbsent(CompanionData.FACTORY, DATA_NAME);
    }

    private static void settle(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        CompanionData data = data(overworld);
        if (data.hasSpawned()) {
            return;
        }

        loadAroundPlayers(server, overworld);

        AiNpcEntity existing = findExisting(server);
        if (existing != null) {
            data.markSpawned();
            OllamaNpcMod.LOGGER.info("[OllamaNPC] adopted the companion already at {}",
                    existing.blockPosition());
            return;
        }

        BlockPos center = overworld.getSharedSpawnPos();
        AiNpcEntity placed = placeNearSpawn(overworld, center,
                ModConfig.snapshot().spawnOffset());
        if (placed == null) {
            // Leave the flag unset so the next session tries again.
            OllamaNpcMod.LOGGER.warn("[OllamaNPC] no room for the companion near {}, will retry", center);
            return;
        }
        data.markSpawned();
        OllamaNpcMod.LOGGER.info("[OllamaNPC] companion placed at {}", placed.blockPosition());
    }

    /** Pulls in the chunks around each player, where an existing companion would be. */
    private static void loadAroundPlayers(MinecraftServer server, ServerLevel overworld) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            BlockPos pos = player.blockPosition();
            for (int dx = -PLAYER_CHUNK_RADIUS; dx <= PLAYER_CHUNK_RADIUS; dx++) {
                for (int dz = -PLAYER_CHUNK_RADIUS; dz <= PLAYER_CHUNK_RADIUS; dz++) {
                    overworld.getChunkAt(pos.offset(dx * 16, 0, dz * 16));
                }
            }
        }
    }

    private static AiNpcEntity findExisting(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof AiNpcEntity npc) {
                    return npc;
                }
            }
        }
        return null;
    }

    /** Walks a ring around the spawn point and takes the first spot that fits. */
    private static AiNpcEntity placeNearSpawn(ServerLevel level, BlockPos center, int offset) {
        AiNpcEntity npc = ModEntities.AI_NPC.get().create(level);
        if (npc == null) {
            OllamaNpcMod.LOGGER.warn("[OllamaNPC] could not instantiate the companion entity");
            return null;
        }

        // The configured offset first, then a wider ring: a spawn point that
        // lands in a lake or against a cliff can leave the inner ring with
        // nowhere at all to stand.
        for (int radius : new int[]{offset, offset * 2}) {
            for (int i = 0; i < DIRECTIONS; i++) {
                double angle = (Math.PI * 2.0D / DIRECTIONS) * i;
                int x = center.getX() + (int) Math.round(Math.cos(angle) * radius);
                int z = center.getZ() + (int) Math.round(Math.sin(angle) * radius);
                if (findFooting(level, npc, x, z, center) == null) {
                    continue;
                }
                npc.setPersistenceRequired();
                if (level.addFreshEntity(npc)) {
                    return npc;
                }
            }
        }

        // Nothing fitted - throw away the unplaced instance.
        npc.discard();
        return null;
    }

    /**
     * Finds a spot in this column where the companion's own box actually fits.
     * <p>
     * The chunk height is only a starting hint: it points at the surface block
     * itself, so the search walks upward from there. Standing on solid ground,
     * dry, and collision-free is the real test - that is also what rejects
     * trees, cliff faces and open water without special-casing any of them.
     */
    private static BlockPos findFooting(ServerLevel level, AiNpcEntity npc, int x, int z, BlockPos center) {
        LevelChunk chunk = level.getChunkAt(new BlockPos(x, level.getMinBuildHeight(), z));
        int hint = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15);
        int ceiling = Math.min(hint + VERTICAL_SEARCH, level.getMaxBuildHeight() - 3);

        for (int y = hint; y <= ceiling; y++) {
            BlockPos feet = new BlockPos(x, y, z);
            if (!level.getFluidState(feet).isEmpty() || !level.getFluidState(feet.above()).isEmpty()) {
                continue;
            }
            BlockPos ground = feet.below();
            if (level.getBlockState(ground).getCollisionShape(level, ground).isEmpty()) {
                continue;
            }
            // She waits facing the point the player arrives at.
            npc.moveTo(x + 0.5D, y, z + 0.5D, yawToward(center, x, z), 0.0F);
            if (level.noCollision(npc)) {
                return feet;
            }
        }
        return null;
    }

    private static float yawToward(BlockPos center, int x, int z) {
        return (float) Math.toDegrees(Math.atan2(
                center.getZ() + 0.5D - z, center.getX() + 0.5D - x)) - 90.0F;
    }

    private CompanionSpawner() {
    }
}
