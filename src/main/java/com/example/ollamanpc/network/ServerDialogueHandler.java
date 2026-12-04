package com.example.ollamanpc.network;

import com.example.ollamanpc.ai.memory.Sessions;
import com.example.ollamanpc.entity.AiNpcEntity;
import com.example.ollamanpc.world.CompanionTracker;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Validates an open-dialogue request and answers with the conversation so far. */
public final class ServerDialogueHandler {

    private static final double MAX_DISTANCE = 10.0D;

    public static void handle(OpenDialoguePayload payload, IPayloadContext context) {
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
            if (CompanionTracker.mayWrite(player, npc)) {
                CompanionTracker.tryAuthorize(player, npc);
                Sessions.begin(npc);
            }
            npc.setPanelOpen(true);
            PacketDistributor.sendToPlayer(player,
                    new NpcDialoguePayload(npc.getId(), npc.conversation().toJson(40)));
        });
    }

    private ServerDialogueHandler() {
    }
}
