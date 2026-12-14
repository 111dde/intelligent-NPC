package com.example.ollamanpc.tools;

import com.example.ollamanpc.OllamaNpcMod;
import com.example.ollamanpc.ai.memory.WorldSnapshot;
import com.example.ollamanpc.ai.memory.WorldSnapshots;
import com.example.ollamanpc.config.ModConfig;
import com.example.ollamanpc.entity.AiNpcEntity;
import com.example.ollamanpc.world.CompanionTracker;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;

/** Captures a live context, runs the gate, then the tool. */
public final class ToolExecutor {

    public static ToolResult run(ServerPlayer player, AiNpcEntity npc, ToolProposal proposal) {
        if (player == null || npc == null || proposal == null || !proposal.present()) {
            return ToolResult.deny("message.ollamanpc.tool.unknown");
        }
        CompanionTool tool = ToolRegistry.get(proposal.toolId()).orElse(null);
        ModConfig.Snapshot config = ModConfig.snapshot();
        WorldSnapshot snap = WorldSnapshots.capture(npc, player);
        long now = npc.level().getGameTime();
        ToolContext ctx = new ToolContext(
                config.toolsEnabled(),
                CompanionTracker.mayWrite(player, npc),
                player.isSpectator(),
                player.distanceTo(npc),
                10.0D,
                now,
                ToolCooldowns.lastUsed(player.getUUID(), proposal.toolId()),
                config.toolCooldownTicks(),
                snap.sceneLabel(),
                snap.day(),
                snap.weather(),
                snap.biome(),
                snap.dimension());
        ToolResult gate = ToolGate.check(ctx, tool, proposal);
        if (!gate.ok()) {
            OllamaNpcMod.LOGGER.info("[OllamaNPC] tool denied id={} reason={}",
                    proposal.toolId(), gate.reasonKey());
            return gate;
        }
        try {
            ToolResult result = tool.execute(ctx, proposal.args() == null ? Map.of() : proposal.args());
            if (result != null && result.ok()) {
                ToolCooldowns.mark(player.getUUID(), proposal.toolId(), now);
            }
            return result == null ? ToolResult.deny("message.ollamanpc.tool.denied") : result;
        } catch (RuntimeException e) {
            OllamaNpcMod.LOGGER.warn("[OllamaNPC] tool failed id={}", proposal.toolId(), e);
            return ToolResult.deny("message.ollamanpc.tool.denied");
        }
    }

    public static Component reason(ToolResult result) {
        String key = result == null || result.reasonKey().isBlank()
                ? "message.ollamanpc.tool.denied"
                : result.reasonKey();
        return Component.translatable(key);
    }

    private ToolExecutor() {
    }
}
