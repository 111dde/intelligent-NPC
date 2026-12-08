package com.example.ollamanpc.world;

import com.example.ollamanpc.OllamaNpcMod;
import com.example.ollamanpc.ai.NpcBrain;
import com.example.ollamanpc.ai.RequestBudget;
import com.example.ollamanpc.ai.behavior.BehaviorSignals;
import com.example.ollamanpc.ai.behavior.AffinityTiers;
import com.example.ollamanpc.ai.behavior.FollowDecision;
import com.example.ollamanpc.config.ModConfig;
import com.example.ollamanpc.entity.AiNpcEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Monster;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * World events, not the NPC tick. Player dialogue wins the thinking lock.
 * Cooldowns keep combat from producing a line every hit.
 */
@EventBusSubscriber(modid = OllamaNpcMod.MODID)
public final class CompanionEvents {

    private static final Map<String, Long> NEXT = new HashMap<>();
    private static boolean healthWasLow;
    private static boolean wasNight;
    private static boolean wasRaining;
    private static boolean sleptThroughNight;

    @SubscribeEvent
    public static void onPlayerHurt(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !isBound(player)) {
            return;
        }
        boolean low = player.getHealth() > 0.0F && player.getHealth() < BehaviorSignals.LOW_HEALTH;
        if (BehaviorSignals.healthDropped(healthWasLow, player.getHealth())) {
            speak(player, "low-health", BehaviorSignals.LOW_HEALTH_TICKS,
                    "玩家生命很低。先开口，一句，不超过15字。");
        }
        healthWasLow = low;
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player) || !isBound(player)) {
            return;
        }
        if (event.getEntity() instanceof Monster) {
            speak(player, "kill", BehaviorSignals.KILL_TICKS,
                    "玩家刚击杀了敌对生物。一句短评，不超过15字。");
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && isBound(player)) {
            speak(player, "respawn", BehaviorSignals.RESPAWN_TICKS,
                    "玩家刚刚重生。一句，不超过15字。");
        }
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !isBound(player)) {
            return;
        }
        MinecraftServer server = player.getServer();
        if (server != null && ModConfig.snapshot().followEnabled()) {
            CompanionMover.bring(server, player);
        }
        if (server != null) {
            CompanionData.get(server).noteVisit(
                    player.level().dimension().location().toString(),
                    player.blockPosition().getX(),
                    player.blockPosition().getY(),
                    player.blockPosition().getZ());
        }
        speak(player, "dimension", BehaviorSignals.DIMENSION_TICKS,
                "玩家换了维度，你跟了过来。一句，不超过15字。");
    }

    @SubscribeEvent
    public static void onSlept(SleepFinishedTimeEvent event) {
        sleptThroughNight = true;
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 20 != 0) {
            return;
        }
        keepNear(event.getServer());
        watchSky(event.getServer());
        AiNpcEntity npc = CompanionTracker.findLoaded(event.getServer());
        if (npc != null) {
            onAffinity(npc, npc.affinity());
        }
    }

    public static void onNpcHurt(AiNpcEntity npc) {
        ServerPlayer player = boundPlayer(npc);
        if (player != null) {
            speak(player, "hurt", BehaviorSignals.HURT_TICKS,
                    "你刚受到了伤害。一句吃痛的话，不超过15字。");
        }
    }

    public static void onReturn(AiNpcEntity npc) {
        ServerPlayer player = boundPlayer(npc);
        if (player != null) {
            speak(player, "return", 0,
                    "玩家离开很久才回来。一句，不超过15字。");
        }
    }

    public static void onAffinity(AiNpcEntity npc, float affinity) {
        if (!ModConfig.snapshot().eventsEnabled()) {
            return;
        }
        MinecraftServer server = serverOf(npc);
        ServerPlayer player = boundPlayer(npc);
        if (server == null || player == null) {
            return;
        }
        CompanionData data = CompanionData.get(server);
        AffinityTiers.Result peek = AffinityTiers.claim(data.affinityTold(), affinity);
        if (peek.tier() == 0 || !canStart(player, npc, "affinity")) {
            return;
        }
        data.claimAffinityTier(affinity);
        NpcBrain.onWorldEvent(player, npc, "你对玩家的好感跨过了" + peek.tier() + "。一句，不超过15字。");
    }

    private static void keepNear(MinecraftServer server) {
        ModConfig.Snapshot config = ModConfig.snapshot();
        if (!config.followEnabled()) {
            return;
        }
        ServerPlayer player = boundOnline(server);
        AiNpcEntity npc = CompanionMover.load(server);
        if (player == null || npc == null || npc.affinity() < config.followMinAffinity()) {
            return;
        }
        if (npc.isPanelOpen() || npc.isOrderedWait()) {
            return;
        }
        boolean sameDimension = npc.level().dimension().equals(player.level().dimension());
        if (player.isCrouching() && sameDimension && npc.distanceTo(player) <= 8.0D) {
            return;
        }
        double distance = sameDimension ? npc.distanceTo(player) : config.followTeleportBlocks();
        FollowDecision.Action action = FollowDecision.choose(
                true, false, npc.affinity(), config.followMinAffinity(),
                distance, sameDimension, true, 0, config.followTeleportBlocks(), false);
        if (action == FollowDecision.Action.TELEPORT) {
            CompanionMover.bring(server, player);
        }
    }

    private static void watchSky(MinecraftServer server) {
        boolean night = !server.overworld().isDay();
        boolean raining = server.overworld().isRaining();
        ServerPlayer player = boundOnline(server);
        if (player != null && BehaviorSignals.enteredNight(wasNight, night, sleptThroughNight)) {
            boolean hostiles = !player.level().getEntitiesOfClass(
                    Monster.class, player.getBoundingBox().inflate(16.0D)).isEmpty();
            if (hostiles) {
                speak(player, "night", BehaviorSignals.NIGHT_TICKS,
                        "入夜了，附近有敌对生物。提醒一句，不超过15字。");
            }
        }
        if (player != null && BehaviorSignals.rainStarted(wasRaining, raining)) {
            speak(player, "rain", BehaviorSignals.RAIN_TICKS, "开始下雨了。一句环境反应，不超过15字。");
        }
        wasNight = night;
        wasRaining = raining;
        sleptThroughNight = false;
    }

    private static void speak(ServerPlayer player, String key, int cooldownTicks, String text) {
        if (!ModConfig.snapshot().eventsEnabled()) {
            return;
        }
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        long now = player.level().getGameTime();
        if (cooldownTicks > 0 && !BehaviorSignals.cooledDown(now, NEXT.getOrDefault(key, 0L))) {
            return;
        }
        AiNpcEntity npc = CompanionMover.load(server);
        if (npc == null || !canStart(player, npc, key)) {
            return;
        }
        if (cooldownTicks > 0) {
            NEXT.put(key, now + cooldownTicks);
        }
        NpcBrain.onWorldEvent(player, npc, text);
    }

    private static boolean canStart(ServerPlayer player, AiNpcEntity npc, String key) {
        if (npc.isThinking()) {
            OllamaNpcMod.LOGGER.info("[OllamaNPC] event dropped, dialogue busy | {}", key);
            return false;
        }
        if (!RequestBudget.hasRoom(System.currentTimeMillis())) {
            OllamaNpcMod.LOGGER.info("[OllamaNPC] event dropped, budget | {}", key);
            return false;
        }
        return isBound(player);
    }

    private static boolean isBound(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return false;
        }
        UUID bound = CompanionData.get(server).boundPlayerUuid();
        return bound != null && bound.equals(player.getUUID());
    }

    @Nullable
    private static ServerPlayer boundOnline(MinecraftServer server) {
        UUID bound = CompanionData.get(server).boundPlayerUuid();
        if (bound == null) {
            return null;
        }
        if (server.getPlayerList().getPlayer(bound) instanceof ServerPlayer player
                && player.isAlive() && !player.isSpectator()) {
            return player;
        }
        return null;
    }

    @Nullable
    private static ServerPlayer boundPlayer(AiNpcEntity npc) {
        if (!(npc.level() instanceof net.minecraft.server.level.ServerLevel level)) {
            return null;
        }
        return boundOnline(level.getServer());
    }

    @Nullable
    private static MinecraftServer serverOf(AiNpcEntity npc) {
        return npc.level() instanceof net.minecraft.server.level.ServerLevel level ? level.getServer() : null;
    }

    private CompanionEvents() {
    }
}
