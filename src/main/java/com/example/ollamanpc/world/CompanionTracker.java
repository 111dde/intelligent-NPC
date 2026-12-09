package com.example.ollamanpc.world;

import com.example.ollamanpc.OllamaNpcMod;
import com.example.ollamanpc.config.ModConfig;
import com.example.ollamanpc.entity.AiNpcEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Keeps {@link CompanionData} in sync while the entity is loaded, and decides
 * who is allowed to change her memory. Location is written even when the bound
 * player is far away; last-seen only advances when they are actually nearby.
 */
@EventBusSubscriber(modid = OllamaNpcMod.MODID)
public final class CompanionTracker {

    private static final double SEEN_RADIUS = 12.0D;

    public static void adopt(AiNpcEntity npc) {
        if (!(npc.level() instanceof ServerLevel level)) {
            return;
        }
        MinecraftServer server = level.getServer();
        CompanionData data = CompanionData.get(server);
        data.recordLocation(npc);
        data.markSpawned();
        UUID bound = data.boundPlayerUuid();
        if (bound != null) {
            npc.roleState().setBoundPlayerUuid(bound);
        }
        npc.roleState().setLastSeenTick(data.lastSeenGameTime());
    }

    public static void onNpcTick(AiNpcEntity npc) {
        if (!(npc.level() instanceof ServerLevel level)) {
            return;
        }
        CompanionData data = CompanionData.get(level.getServer());
        data.recordLocation(npc);
        if (npc.hasHome() && npc.homePos() != null) {
            data.noteBirth(level.dimension().location().toString(),
                    npc.homePos().getX(), npc.homePos().getY(), npc.homePos().getZ());
        }

        UUID boundId = data.boundPlayerUuid();
        if (boundId != null) {
            npc.roleState().setBoundPlayerUuid(boundId);
            Player bound = level.getPlayerByUUID(boundId);
            boolean nearby = bound != null && bound.isAlive() && !bound.isSpectator()
                    && npc.distanceTo(bound) <= SEEN_RADIUS;
            boolean pendingBefore = data.absence().pendingUneasy();
            data.onProximity(level.getGameTime(), nearby,
                    ModConfig.snapshot().uneasyAfterSeconds());
            if (!pendingBefore && data.absence().pendingUneasy()) {
                CompanionEvents.onReturn(npc);
            }
        }
        npc.roleState().setLastSeenTick(data.lastSeenGameTime());
    }

    /**
     * First interaction (or first login) binds the player. Anyone else can
     * watch the bubble but cannot write memory.
     */
    public static boolean mayWrite(ServerPlayer player, AiNpcEntity npc) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return false;
        }
        UUID bound = CompanionData.get(server).boundPlayerUuid();
        return bound == null || bound.equals(player.getUUID());
    }

    @Nullable
    public static ServerPlayer findBoundPlayer(MinecraftServer server) {
        UUID id = CompanionData.get(server).boundPlayerUuid();
        if (id == null) {
            return null;
        }
        ServerPlayer player = server.getPlayerList().getPlayer(id);
        if (player == null || !player.isAlive() || player.isSpectator()) {
            return null;
        }
        return player;
    }

    @Nullable
    public static AiNpcEntity findLoaded(MinecraftServer server) {
        CompanionData data = CompanionData.get(server);
        UUID id = data.companionUuid();
        if (id != null) {
            for (ServerLevel level : server.getAllLevels()) {
                if (level.getEntity(id) instanceof AiNpcEntity npc) {
                    return npc;
                }
            }
        }
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof AiNpcEntity npc) {
                    return npc;
                }
            }
        }
        return null;
    }

    public static boolean tryAuthorize(ServerPlayer player, AiNpcEntity npc) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return false;
        }
        CompanionData data = CompanionData.get(server);
        data.recordLocation(npc);
        if (data.bindIfAbsent(player.getUUID())) {
            npc.roleState().setBoundPlayerUuid(player.getUUID());
            npc.roleState().setLastSeenTick(data.lastSeenGameTime());
            return true;
        }
        player.sendSystemMessage(Component.translatable("message.ollamanpc.not_your_companion")
                .withStyle(ChatFormatting.GRAY));
        return false;
    }

    public static boolean leftTooLong(AiNpcEntity npc, int uneasyAfterSeconds) {
        if (!(npc.level() instanceof ServerLevel level)) {
            return false;
        }
        CompanionData data = CompanionData.get(level.getServer());
        return data.absence().leftTooLong(
                level.getGameTime(), Math.max(1, uneasyAfterSeconds) * 20L);
    }

    /** After the first line that used the return mood, start counting presence again. */
    public static void consumeReturn(AiNpcEntity npc) {
        if (!(npc.level() instanceof ServerLevel level)) {
            return;
        }
        CompanionData data = CompanionData.get(level.getServer());
        data.consumeReturn(level.getGameTime());
        npc.roleState().setLastSeenTick(data.lastSeenGameTime());
    }

    @SubscribeEvent
    public static void onJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        if (event.getEntity() instanceof AiNpcEntity npc) {
            adopt(npc);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()) {
            return;
        }
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        CompanionData data = CompanionData.get(server);
        data.bindIfAbsent(player.getUUID());
        if (player.getUUID().equals(data.boundPlayerUuid())) {
            player.sendSystemMessage(Component.translatable("message.ollamanpc.welcome")
                    .withStyle(ChatFormatting.GRAY));
        }
        OllamaNpcMod.LOGGER.info("[OllamaNPC] companion locator {}", data.describe());
    }

    private CompanionTracker() {
    }
}
