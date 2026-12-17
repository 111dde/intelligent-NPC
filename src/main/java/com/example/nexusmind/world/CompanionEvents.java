package com.example.nexusmind.world;

import com.example.nexusmind.NexusMindMod;
import com.example.nexusmind.ai.NpcBrain;
import com.example.nexusmind.ai.RequestBudget;
import com.example.nexusmind.ai.behavior.BehaviorSignals;
import com.example.nexusmind.ai.behavior.AffinityTiers;
import com.example.nexusmind.ai.behavior.CompanionCare;
import com.example.nexusmind.ai.behavior.FollowDecision;
import com.example.nexusmind.ai.behavior.RelationStage;
import com.example.nexusmind.ai.memory.FactExtractor;
import com.example.nexusmind.ai.memory.PlaceLog;
import com.example.nexusmind.ai.memory.RelationFact;
import com.example.nexusmind.config.ModConfig;
import com.example.nexusmind.entity.AiNpcEntity;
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
@EventBusSubscriber(modid = NexusMindMod.MODID)
public final class CompanionEvents {

    private static final Map<String, Long> NEXT = new HashMap<>();
    private static boolean healthWasLow;
    private static boolean wasNight;
    private static boolean wasRaining;
    private static boolean sleptThroughNight;
    private static boolean wasNearForGreet;

    @SubscribeEvent
    public static void onPlayerHurt(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !isBound(player)) {
            return;
        }
        boolean low = player.getHealth() > 0.0F && player.getHealth() < BehaviorSignals.LOW_HEALTH;
        if (BehaviorSignals.healthDropped(healthWasLow, player.getHealth())) {
            AiNpcEntity npc = CompanionMover.load(player.getServer());
            RelationStage.Id stage = npc == null
                    ? RelationStage.Id.STRANGER
                    : RelationStage.of(npc.affinity());
            if (RelationStage.allowsProactiveCare(stage) && npc != null) {
                CompanionCare.onProactiveCare(npc);
                speak(player, "low-health", BehaviorSignals.LOW_HEALTH_TICKS,
                        "玩家生命很低。主动关心，一句，不超过15字。");
            } else if (stage != RelationStage.Id.STRANGER) {
                speak(player, "low-health", BehaviorSignals.LOW_HEALTH_TICKS,
                        "玩家生命很低。提醒一句，不超过15字。");
            }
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
            String dimension = player.level().dimension().location().toString();
            var visit = CompanionData.get(server).observeVisit(
                    dimension,
                    player.blockPosition().getX(),
                    player.blockPosition().getY(),
                    player.blockPosition().getZ());
            if (visit == PlaceLog.VisitKind.AGAIN) {
                String label = CompanionData.get(server).placeLabel(dimension);
                AiNpcEntity npc = CompanionTracker.findLoaded(server);
                if (npc != null) {
                    ModConfig.Snapshot config = ModConfig.snapshot();
                    var episode = FactExtractor.fromPlaceRevisit(
                            label, npc.level().getGameTime(), player.getUUID().toString());
                    npc.roleState().addEpisode(episode, config.memoryMaxEpisodes());
                    npc.roleState().addRelationFact(RelationFact.confirmed(
                            episode.createdTick(), RelationFact.SOURCE_RULE,
                            episode.text(), player.getUUID().toString()));
                }
                speak(player, "revisit", BehaviorSignals.DIMENSION_TICKS,
                        "你们又来到了" + (label.isBlank() ? "这里" : label) + "。提起上次，一句，不超过15字。");
            } else {
                speak(player, "dimension", BehaviorSignals.DIMENSION_TICKS,
                        "玩家换了维度，你跟了过来。一句，不超过15字。");
            }
        } else {
            speak(player, "dimension", BehaviorSignals.DIMENSION_TICKS,
                    "玩家换了维度，你跟了过来。一句，不超过15字。");
        }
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
        tickGreeting(event.getServer());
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

    public static void onCombatAlert(AiNpcEntity npc) {
        if (!ModConfig.snapshot().combatAssist()) {
            return;
        }
        ServerPlayer player = boundPlayer(npc);
        if (player != null) {
            speak(player, "combat-alert", BehaviorSignals.NIGHT_TICKS,
                    "附近有敌对生物。提醒并警戒，一句，不超过15字。不要说自己会动手。");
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
        CompanionCare.onTierReached(npc, player, peek.tier());
        String stage = RelationStage.label(RelationStage.of(affinity));
        NpcBrain.onWorldEvent(player, npc,
                "你对玩家的好感跨过了" + peek.tier() + "，关系到了「" + stage
                        + "」。主动关心一次，一句，不超过15字。");
    }

    private static void tickGreeting(MinecraftServer server) {
        ServerPlayer player = boundOnline(server);
        AiNpcEntity npc = CompanionTracker.findLoaded(server);
        if (player == null || npc == null || npc.isPanelOpen() || npc.isOrderedSit() || npc.isOrderedWait()) {
            wasNearForGreet = false;
            return;
        }
        if (!npc.level().dimension().equals(player.level().dimension())) {
            wasNearForGreet = false;
            return;
        }
        double distance = npc.distanceTo(player);
        if (distance > 8.0D) {
            wasNearForGreet = false;
            return;
        }
        boolean near = distance <= 6.0D;
        RelationStage.Id stage = RelationStage.of(npc.affinity());
        if (near && !wasNearForGreet
                && RelationStage.allowsGreeting(stage)
                && npc.roleState().canGreet(player.level().getGameTime())) {
            npc.roleState().markGreet(player.level().getGameTime(), RelationStage.greetCooldownTicks(stage));
            CompanionCare.onGreeting(npc);
            speak(player, "greet", 0,
                    "玩家刚走近你。按「" + RelationStage.label(stage)
                            + "」关系简短打招呼，一句，不超过15字。");
        }
        if (near) {
            wasNearForGreet = true;
        }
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
        if (npc.isPanelOpen() || npc.isOrderedWait() || npc.isOrderedSit() || npc.isOrderedGoHome()) {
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
            NexusMindMod.LOGGER.info("[NexusMind] event dropped, dialogue busy | {}", key);
            return false;
        }
        if (!RequestBudget.hasRoom(System.currentTimeMillis())) {
            NexusMindMod.LOGGER.info("[NexusMind] event dropped, budget | {}", key);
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
