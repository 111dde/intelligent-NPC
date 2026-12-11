package com.example.ollamanpc.network;

import com.example.ollamanpc.ai.memory.Sessions;
import com.example.ollamanpc.entity.AiNpcEntity;
import com.example.ollamanpc.security.DialoguePanelAccess;
import com.example.ollamanpc.world.CompanionTracker;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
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
            boolean mayWrite = CompanionTracker.mayWrite(player, npc);
            if (!DialoguePanelAccess.mayOpenPrivatePanel(mayWrite)) {
                player.sendSystemMessage(Component.translatable("message.ollamanpc.not_your_companion")
                        .withStyle(ChatFormatting.GRAY));
                return;
            }
            if (!CompanionTracker.tryAuthorize(player, npc)) {
                return;
            }
            Sessions.begin(npc);
            npc.setPanelOpen(true);
            PacketDistributor.sendToPlayer(player,
                    new NpcDialoguePayload(npc.getId(),
                            DialoguePanelAccess.historyJsonForViewer(true, npc.conversation().toJson(40))));
        });
    }

    private ServerDialogueHandler() {
    }
}
