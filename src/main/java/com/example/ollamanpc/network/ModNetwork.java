package com.example.ollamanpc.network;

import com.example.ollamanpc.OllamaNpcMod;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Server-bound payloads only. Client-bound ones are registered by
 * client.ClientNetwork so a dedicated server never touches a client-only class.
 */
@EventBusSubscriber(modid = OllamaNpcMod.MODID)
public final class ModNetwork {

    public static final String PROTOCOL_VERSION = "4";

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);
        registrar.playToServer(ChatToNpcPayload.TYPE, ChatToNpcPayload.CODEC, ServerChatHandler::handle);
        registrar.playToServer(OpenDialoguePayload.TYPE, OpenDialoguePayload.CODEC,
                ServerDialogueHandler::handle);
        registrar.playToServer(NpcActionPayload.TYPE, NpcActionPayload.CODEC,
                ServerActionHandler::handle);
        registrar.playToServer(CloseDialoguePayload.TYPE, CloseDialoguePayload.CODEC,
                ServerCloseDialogueHandler::handle);
        registrar.playToServer(PersonaCatalogRequestPayload.TYPE, PersonaCatalogRequestPayload.CODEC,
                ServerPersonaHandler::handleCatalog);
        registrar.playToServer(PersonaDetailRequestPayload.TYPE, PersonaDetailRequestPayload.CODEC,
                ServerPersonaHandler::handleDetail);
        registrar.playToServer(PersonaSelectPayload.TYPE, PersonaSelectPayload.CODEC,
                ServerPersonaHandler::handleSelect);
        registrar.playToServer(PersonaSavePayload.TYPE, PersonaSavePayload.CODEC,
                ServerPersonaHandler::handleSave);
    }

    private ModNetwork() {
    }
}
