package com.example.ollamanpc.client;

import com.example.ollamanpc.OllamaNpcMod;
import com.example.ollamanpc.entity.AiNpcEntity;
import com.example.ollamanpc.network.MemoryViewPayload;
import com.example.ollamanpc.network.ModNetwork;
import com.example.ollamanpc.network.NpcDialoguePayload;
import com.example.ollamanpc.network.NpcReactionPayload;
import com.example.ollamanpc.network.NpcReplyPayload;
import com.example.ollamanpc.network.NpcSpeechPayload;
import com.example.ollamanpc.network.PersonaCatalogPayload;
import com.example.ollamanpc.network.PersonaDetailPayload;
import com.example.ollamanpc.client.voice.VoiceClient;
import com.example.ollamanpc.persona.Persona;
import com.example.ollamanpc.persona.PersonaParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Client-bound payloads. Separate from ModNetwork so a dedicated server never loads this. */
@EventBusSubscriber(modid = OllamaNpcMod.MODID, value = Dist.CLIENT)
public final class ClientNetwork {

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(ModNetwork.PROTOCOL_VERSION);
        registrar.playToClient(NpcDialoguePayload.TYPE, NpcDialoguePayload.CODEC, ClientNetwork::onDialogue);
        registrar.playToClient(NpcReplyPayload.TYPE, NpcReplyPayload.CODEC, ClientNetwork::onReply);
        registrar.playToClient(NpcSpeechPayload.TYPE, NpcSpeechPayload.CODEC, ClientNetwork::onSpeech);
        registrar.playToClient(NpcReactionPayload.TYPE, NpcReactionPayload.CODEC, ClientNetwork::onReaction);
        registrar.playToClient(MemoryViewPayload.TYPE, MemoryViewPayload.CODEC, ClientNetwork::onMemory);
        registrar.playToClient(PersonaCatalogPayload.TYPE, PersonaCatalogPayload.CODEC, ClientNetwork::onPersonaCatalog);
        registrar.playToClient(PersonaDetailPayload.TYPE, PersonaDetailPayload.CODEC, ClientNetwork::onPersonaDetail);
    }

    private static void onDialogue(NpcDialoguePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> DialogueClient.openPanel(payload));
    }

    private static void onReply(NpcReplyPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> DialogueClient.appendReply(payload));
    }

    private static void onSpeech(NpcSpeechPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> VoiceClient.onSpeech(payload.entityId(), payload.text(), payload.voiceId()));
    }

    private static void onMemory(MemoryViewPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> DialogueClient.showMemory(payload));
    }

    private static void onPersonaCatalog(PersonaCatalogPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> DialogueClient.openPersonaSelect(payload));
    }

    private static void onPersonaDetail(PersonaDetailPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level == null
                    || !(minecraft.level.getEntity(payload.entityId()) instanceof AiNpcEntity npc)) {
                return;
            }
            Persona persona;
            try {
                persona = PersonaParser.parse(payload.json());
            } catch (Exception e) {
                return;
            }
            Screen parent = minecraft.screen instanceof PersonaSelectScreen select ? select : minecraft.screen;
            minecraft.setScreen(new PersonaEditScreen(npc, parent, persona, payload.builtin()));
        });
    }

    private static void onReaction(NpcReactionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level != null
                    && minecraft.level.getEntity(payload.entityId()) instanceof AiNpcEntity npc) {
                npc.triggerAnim("main", payload.reaction());
            }
        });
    }

    private ClientNetwork() {
    }
}
