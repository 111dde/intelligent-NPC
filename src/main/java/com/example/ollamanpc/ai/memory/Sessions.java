package com.example.ollamanpc.ai.memory;

import com.example.ollamanpc.OllamaNpcMod;
import com.example.ollamanpc.ai.NpcBrain;
import com.example.ollamanpc.config.ModConfig;
import com.example.ollamanpc.entity.AiNpcEntity;
import com.example.ollamanpc.world.CompanionData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;

import java.util.UUID;

public final class Sessions {

    public static void begin(AiNpcEntity npc) {
        npc.session().noteActivity(npc.conversation(), npc.level().getGameTime());
    }

    public static void end(AiNpcEntity npc) {
        DialogueSession session = npc.session();
        if (!session.active()) {
            return;
        }
        NpcBrain.abandon(npc);
        int from = session.startIndex(npc.conversation());
        session.close();
        UUID bound = npc.roleState().boundPlayerUuid();
        String playerId = bound == null ? "" : bound.toString();
        // Sweep only: event-triggered writers already ran during the session.
        int cap = ModConfig.snapshot().memoryMaxEpisodes();
        for (Episode episode : FactExtractor.fromSession(
                npc.conversation().turns(), from, npc.level().getGameTime(), playerId)) {
            npc.roleState().addEpisode(episode, cap);
            npc.roleState().addRelationFact(RelationFact.confirmed(
                    episode.createdTick(), RelationFact.SOURCE_RULE, episode.text(), playerId));
        }
        OllamaNpcMod.LOGGER.info("[OllamaNPC] session closed, recalled {} episode(s)",
                npc.roleState().episodes().size());
    }

    public static void tick(AiNpcEntity npc) {
        if (!(npc.level() instanceof ServerLevel level) || !npc.session().active()) {
            return;
        }
        ModConfig.Snapshot config = ModConfig.snapshot();
        boolean close = playerClose(npc, config.sessionEndDistance());
        if (npc.requests().isOpen() && close) {
            npc.session().noteActivity(npc.conversation(), level.getGameTime());
        }
        int idleTicks = Math.max(1, config.sessionIdleSeconds()) * 20;
        if (npc.session().shouldEnd(level.getGameTime(), close, idleTicks)) {
            end(npc);
        }
    }

    private static boolean playerClose(AiNpcEntity npc, int endDistance) {
        if (!(npc.level() instanceof ServerLevel level)) {
            return false;
        }
        UUID bound = CompanionData.get(level.getServer()).boundPlayerUuid();
        if (bound == null) {
            bound = npc.roleState().boundPlayerUuid();
        }
        if (bound == null) {
            return false;
        }
        Player player = level.getPlayerByUUID(bound);
        return player != null && player.isAlive() && !player.isSpectator()
                && npc.distanceTo(player) <= endDistance;
    }

    private Sessions() {
    }
}
