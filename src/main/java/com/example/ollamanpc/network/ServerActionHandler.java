package com.example.ollamanpc.network;

import com.example.ollamanpc.ai.NpcInteractions;
import com.example.ollamanpc.entity.AiNpcEntity;
import com.example.ollamanpc.world.CompanionTracker;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Validates an interaction request. The client is never trusted with the effect. */
public final class ServerActionHandler {

    private static final double MAX_DISTANCE = 10.0D;

    public static void handle(NpcActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            Entity entity = player.level().getEntity(payload.entityId());
            if (!(entity instanceof AiNpcEntity npc)) {
                return;
            }
            if (player.distanceTo(npc) > MAX_DISTANCE || !player.hasLineOfSight(npc)) {
                return;
            }
            if (!CompanionTracker.tryAuthorize(player, npc)) {
                return;
            }
            String action = payload.action();
            if (action == null || action.isBlank() || action.length() > 64) {
                return;
            }
            NpcInteractions.perform(player, npc, action);
        });
    }

    private ServerActionHandler() {
    }
}
