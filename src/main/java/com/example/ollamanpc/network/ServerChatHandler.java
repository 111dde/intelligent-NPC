package com.example.ollamanpc.network;

import com.example.ollamanpc.ai.NpcBrain;
import com.example.ollamanpc.entity.AiNpcEntity;
import com.example.ollamanpc.world.CompanionTracker;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server side. The entity id reported by the client is NOT trustworthy: it is
 * re-validated against distance and line of sight, otherwise a modified client
 * could open a conversation with any NPC on the server.
 */
public final class ServerChatHandler {

    private static final double MAX_DISTANCE = 10.0D;
    private static final int MAX_MESSAGE_LENGTH = 256;

    public static void handle(ChatToNpcPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            Entity entity = player.level().getEntity(payload.entityId());
            if (!(entity instanceof AiNpcEntity npc)) {
                return;
            }
            if (player.distanceTo(npc) > MAX_DISTANCE) {
                return;
            }
            if (!player.hasLineOfSight(npc)) {
                return;
            }
            String message = payload.message().strip();
            if (message.isEmpty() || message.length() > MAX_MESSAGE_LENGTH) {
                return;
            }
            if (!CompanionTracker.tryAuthorize(player, npc)) {
                return;
            }
            NpcBrain.onPlayerMessage(player, npc, message);
        });
    }

    private ServerChatHandler() {
    }
}
