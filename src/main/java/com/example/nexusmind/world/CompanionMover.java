package com.example.nexusmind.world;

import com.example.nexusmind.NexusMindMod;
import com.example.nexusmind.ai.behavior.LandingSpots;
import com.example.nexusmind.entity.AiNpcEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
//import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** Loads the companion if her chunk is cold, then puts her on a safe block near the player. */
public final class CompanionMover {

    @Nullable
    public static AiNpcEntity load(MinecraftServer server) {
        AiNpcEntity live = CompanionTracker.findLoaded(server);
        if (live != null) {
            return live;
        }
        CompanionData data = CompanionData.get(server);
        if (data.companionUuid() == null || data.lastPos() == null || data.dimension().isBlank()) {
            return null;
        }
        ResourceLocation id = ResourceLocation.tryParse(data.dimension());
        if (id == null) {
            return null;
        }
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
        if (level == null) {
            return null;
        }
        BlockPos pos = data.lastPos();
        level.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
        Entity entity = level.getEntity(data.companionUuid());
        return entity instanceof AiNpcEntity npc ? npc : null;
    }

    /**
     * @return the companion in the player's dimension when a landing spot existed
     */
    @Nullable
    public static AiNpcEntity bring(MinecraftServer server, ServerPlayer player) {
        AiNpcEntity npc = load(server);
        if (npc == null || npc.isRemoved()) {
            return null;
        }
        return bringNear(server, npc, player.serverLevel(), player.blockPosition(), player.getYRot());
    }

    /** Same-world or cross-dimension teleport to a safe block near the target. */
    @Nullable
    public static AiNpcEntity bringNear(MinecraftServer server, AiNpcEntity npc,
                                          ServerLevel destination, BlockPos near, float yaw) {
        if (npc == null || npc.isRemoved() || destination == null || near == null) {
            return null;
        }
        if (!npc.canTeleport(destination.getGameTime())) {
            return npc;
        }
        BlockPos spot = findSpot(destination, near);
        if (spot == null && standable(destination, near)) {
            spot = near.immutable();
        }
        if (spot == null) {
            npc.delayTeleport(destination.getGameTime(), 20);
            NexusMindMod.LOGGER.info("[NexusMind] teleport skipped, no safe block near {}", near);
            return npc;
        }
        AiNpcEntity moved = move(npc, destination, spot, yaw);
        if (moved != null) {
            moved.delayTeleport(destination.getGameTime(), 20);
            CompanionData.get(server).recordLocation(moved);
        }
        return moved;
    }

    @Nullable
    public static ServerLevel levelOf(MinecraftServer server, String dimension) {
        if (dimension == null || dimension.isBlank()) {
            return null;
        }
        ResourceLocation id = ResourceLocation.tryParse(dimension);
        if (id == null) {
            return null;
        }
        return server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }

    @Nullable
    public static BlockPos findSpot(ServerLevel level, BlockPos playerPos) {
        for (int[] column : LandingSpots.candidates(playerPos.getX(), playerPos.getZ())) {
            for (int dy = 2; dy >= -2; dy--) {
                BlockPos feet = new BlockPos(column[0], playerPos.getY() + dy, column[1]);
                if (standable(level, feet)) {
                    return feet;
                }
            }
        }
        return null;
    }

    @Nullable
    private static AiNpcEntity move(AiNpcEntity npc, ServerLevel destination, BlockPos spot, float yaw) {
        double x = spot.getX() + 0.5D;
        double y = spot.getY();
        double z = spot.getZ() + 0.5D;
        npc.unRide();
        npc.getNavigation().stop();
        if (npc.level() == destination) {
            npc.teleportTo(x, y, z);
            npc.setYRot(yaw);
            npc.setYHeadRot(yaw);
            npc.fallDistance = 0.0F;
            return npc;
        }
        Entity moved = npc.changeDimension(new net.minecraft.world.level.portal.DimensionTransition(
                destination,
                new Vec3(x, y, z),
                Vec3.ZERO,
                yaw,
                npc.getXRot(),
                net.minecraft.world.level.portal.DimensionTransition.DO_NOTHING));
        if (moved instanceof AiNpcEntity companion) {
            companion.fallDistance = 0.0F;
            return companion;
        }
        return null;
    }

    private static boolean standable(ServerLevel level, BlockPos feet) {
        BlockState ground = level.getBlockState(feet.below());
        BlockState body = level.getBlockState(feet);
        BlockState head = level.getBlockState(feet.above());
        if (!body.isAir() || !head.isAir()) {
            return false;
        }
        if (!ground.isFaceSturdy(level, feet.below(), Direction.UP)) {
            return false;
        }
        if (ground.getFluidState().is(FluidTags.LAVA) || body.getFluidState().is(FluidTags.LAVA)) {
            return false;
        }
        if (body.is(BlockTags.FIRE) || ground.is(Blocks.MAGMA_BLOCK) || ground.is(Blocks.CACTUS)) {
            return false;
        }
        return level.noCollision(new net.minecraft.world.phys.AABB(feet));
    }

    private CompanionMover() {
    }
}
