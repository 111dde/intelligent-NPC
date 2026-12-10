package com.example.ollamanpc.client;

import com.example.ollamanpc.OllamaNpcMod;
import com.example.ollamanpc.ai.ChatTurn;
import com.example.ollamanpc.ai.Conversation;
import com.example.ollamanpc.entity.AiNpcEntity;
import com.example.ollamanpc.network.ChatToNpcPayload;
import com.example.ollamanpc.network.CloseDialoguePayload;
import com.example.ollamanpc.network.MemoryViewPayload;
import com.example.ollamanpc.network.NpcDialoguePayload;
import com.example.ollamanpc.network.NpcReplyPayload;
import com.example.ollamanpc.network.OpenDialoguePayload;
import com.example.ollamanpc.network.PersonaCatalogPayload;
import net.minecraft.network.chat.Component;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * Right-click on an NPC asks the server for the conversation, which answers by
 * opening the dialogue panel. The panel is not opened locally on the click, so
 * the server stays the authority on whether the interaction is allowed.
 */
@EventBusSubscriber(modid = OllamaNpcMod.MODID, value = Dist.CLIENT)
public final class DialogueClient {

    private static NpcDialogueScreen activeScreen;

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof AiNpcEntity npc)) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || event.getEntity() != minecraft.player) {
            return;
        }
        // Cancel so the click never also triggers a vanilla interaction.
        event.setCanceled(true);
        PacketDistributor.sendToServer(new OpenDialoguePayload(npc.getId()));
    }

    static void openPanel(NpcDialoguePayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null
                || !(minecraft.level.getEntity(payload.entityId()) instanceof AiNpcEntity npc)) {
            return;
        }
        List<ChatTurn> history = Conversation.fromJson(payload.historyJson());
        activeScreen = new NpcDialogueScreen(npc, history);
        minecraft.setScreen(activeScreen);
    }

    static void showMemory(MemoryViewPayload payload) {
        if (activeScreen != null && activeScreen.npcId() == payload.entityId()) {
            activeScreen.showMemory(payload.text());
        }
    }

    static void appendReply(NpcReplyPayload payload) {
        if (activeScreen != null && activeScreen.npcId() == payload.entityId()) {
            activeScreen.appendNpcLine(payload.text());
        }
    }

    /** Shared text send path for typed chat and ASR. */
    public static void sendPlayerText(int entityId, String message) {
        String text = message == null ? "" : message.strip();
        if (text.isEmpty()) {
            return;
        }
        if (activeScreen != null && activeScreen.npcId() == entityId) {
            activeScreen.appendUserLine(text);
        } else {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != null) {
                minecraft.player.displayClientMessage(
                        Component.literal("§7[You -> NPC] §f" + text), false);
            }
        }
        PacketDistributor.sendToServer(new ChatToNpcPayload(entityId, text));
    }

    public static Integer activeNpcId() {
        return activeScreen == null ? null : activeScreen.npcId();
    }

    static void openPersonaSelect(PersonaCatalogPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null
                || !(minecraft.level.getEntity(payload.entityId()) instanceof AiNpcEntity npc)) {
            return;
        }
        Screen current = minecraft.screen;
        if (current instanceof PersonaSelectScreen select && select.npcId() == payload.entityId()) {
            select.applyCatalog(payload.activeId(), payload.catalog());
            return;
        }
        // Prefer the dialogue panel as parent so edit/select close back into the companion panel.
        Screen parent = activeScreen != null ? activeScreen : current;
        minecraft.setScreen(new PersonaSelectScreen(npc, parent, payload.activeId(), payload.catalog()));
    }

    static void onScreenClosed() {
        if (activeScreen != null) {
            PacketDistributor.sendToServer(new CloseDialoguePayload(activeScreen.npcId()));
        }
        activeScreen = null;
    }

    private DialogueClient() {
    }
}
