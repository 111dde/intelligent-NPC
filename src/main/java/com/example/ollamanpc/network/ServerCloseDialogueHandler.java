package com.example.ollamanpc.network;

import com.example.ollamanpc.ai.memory.Sessions;
import com.example.ollamanpc.entity.AiNpcEntity;
import com.example.ollamanpc.world.CompanionTracker;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class ServerCloseDialogueHandler {

    public static void handle(CloseDialoguePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            Entity entity = player.level().getEntity(payload.entityId());
            if (!(entity instanceof AiNpcEntity npc)) {
                return;
            }
            // Panel open state is shared on the entity; only the bound writer may change it.
            if (!CompanionTracker.mayWrite(player, npc)) {
                return;
            }
            npc.setPanelOpen(false);
            Sessions.end(npc);
        });
    }

    private ServerCloseDialogueHandler() {
    }
}
