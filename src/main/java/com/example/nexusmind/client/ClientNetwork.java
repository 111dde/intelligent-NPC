package com.example.nexusmind.client;

import com.example.nexusmind.NexusMindMod;
import com.example.nexusmind.entity.AiNpcEntity;
import com.example.nexusmind.network.MemoryViewPayload;
import com.example.nexusmind.network.ModNetwork;
import com.example.nexusmind.network.NpcDialoguePayload;
import com.example.nexusmind.network.NpcReactionPayload;
import com.example.nexusmind.network.NpcReplyPayload;
import com.example.nexusmind.network.NpcSpeechPayload;
import com.example.nexusmind.network.PersonaCatalogPayload;
import com.example.nexusmind.network.PersonaDetailPayload;
import com.example.nexusmind.client.voice.VoiceClient;
import com.example.nexusmind.persona.Persona;
import com.example.nexusmind.persona.PersonaParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Client-bound payloads. Separate from ModNetwork so a dedicated server never loads this. */
@EventBusSubscriber(modid = NexusMindMod.MODID, value = Dist.CLIENT)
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
                // Local FP arm if this client is in dialogue with her (panel may have
                // already started the pose; replay is harmless and covers non-panel paths).
                if (DialogueClient.activeNpcId() != null
                        && DialogueClient.activeNpcId() == payload.entityId()) {
                    FirstPersonTouch.play(payload.reaction(), npc);
                }
            }
        });
    }

    private ClientNetwork() {
    }
}
