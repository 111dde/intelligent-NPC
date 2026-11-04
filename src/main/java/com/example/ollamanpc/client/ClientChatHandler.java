package com.example.ollamanpc.client;

import com.example.ollamanpc.OllamaNpcMod;
import com.example.ollamanpc.entity.AiNpcEntity;
import com.example.ollamanpc.network.ChatToNpcPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientChatEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Intercepts the vanilla chat box. When the crosshair is on one of our NPCs the
 * message is rerouted to that NPC instead of being broadcast as normal chat.
 *
 * Listens on the GAME bus (the default), not the mod bus: ClientChatEvent is not
 * an IModBusEvent.
 */
@EventBusSubscriber(modid = OllamaNpcMod.MODID, value = Dist.CLIENT)
public final class ClientChatHandler {

    private static final double REACH = 8.0D;

    @SubscribeEvent
    public static void onClientChat(ClientChatEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            return;
        }
        AiNpcEntity npc = crosshairNpc(minecraft);
        if (npc == null) {
            return;
        }
        event.setCanceled(true);
        PacketDistributor.sendToServer(new ChatToNpcPayload(npc.getId(), event.getMessage()));
        minecraft.player.displayClientMessage(
                Component.literal("§7[You -> " + npc.getName().getString() + "] §f" + event.getMessage()),
                false);
    }

    /**
     * Since 1.20.5 the crosshair entity pick is stored straight into
     * Minecraft.hitResult as an EntityHitResult. crosshairPickEntity is kept as a
     * second source so this keeps working if that ever changes back.
     */
    private static AiNpcEntity crosshairNpc(Minecraft minecraft) {
        AiNpcEntity npc = null;
        if (minecraft.hitResult instanceof EntityHitResult hit
                && hit.getEntity() instanceof AiNpcEntity target) {
            npc = target;
        } else {
            Entity entity = minecraft.crosshairPickEntity;
            if (entity instanceof AiNpcEntity target) {
                npc = target;
            }
        }
        if (npc == null || minecraft.player.distanceTo(npc) > REACH) {
            return null;
        }
        return npc;
    }

    private ClientChatHandler() {
    }
}
