package com.example.ollamanpc.network;

import com.example.ollamanpc.entity.AiNpcEntity;
import com.example.ollamanpc.persona.Persona;
import com.example.ollamanpc.persona.PersonaFiles;
import com.example.ollamanpc.persona.PersonaParser;
import com.example.ollamanpc.persona.PersonaRegistry;
import com.example.ollamanpc.persona.PersonaSwitch;
import com.example.ollamanpc.world.CompanionTracker;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Persona catalog / select / save. Server owns the files and the entity id. */
public final class ServerPersonaHandler {

    private static final double MAX_DISTANCE = 10.0D;
    private static final int MAX_JSON_CHARS = 12_000;

    public static void handleCatalog(PersonaCatalogRequestPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            AiNpcEntity npc = authorizedNpc(context, payload.entityId());
            if (npc == null || !(context.player() instanceof ServerPlayer player)) {
                return;
            }
            PacketDistributor.sendToPlayer(player, new PersonaCatalogPayload(
                    npc.getId(), npc.personaId(), PersonaRegistry.catalogText()));
        });
    }

    public static void handleDetail(PersonaDetailRequestPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            AiNpcEntity npc = authorizedNpc(context, payload.entityId());
            if (npc == null || !(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (!PersonaRegistry.exists(payload.personaId())) {
                player.sendSystemMessage(Component.translatable(
                        "command.ollamanpc.persona.unknown", payload.personaId()));
                return;
            }
            Persona persona = PersonaRegistry.get(payload.personaId());
            PacketDistributor.sendToPlayer(player, new PersonaDetailPayload(
                    npc.getId(),
                    PersonaParser.toJson(persona),
                    PersonaRegistry.isBuiltin(persona.id())));
        });
    }

    public static void handleSelect(PersonaSelectPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            AiNpcEntity npc = authorizedNpc(context, payload.entityId());
            if (npc == null || !(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (!PersonaRegistry.exists(payload.personaId())) {
                player.sendSystemMessage(Component.translatable(
                        "command.ollamanpc.persona.unknown", payload.personaId()));
                return;
            }
            if (payload.personaId().equals(npc.personaId())) {
                player.sendSystemMessage(Component.translatable(
                        "command.ollamanpc.persona.set", npc.persona().displayName()));
                return;
            }
            if (!PersonaSwitch.apply(npc, payload.personaId())) {
                player.sendSystemMessage(Component.translatable("message.ollamanpc.persona.unchanged"));
                return;
            }
            player.sendSystemMessage(Component.translatable(
                    "command.ollamanpc.persona.set", npc.persona().displayName()));
            PacketDistributor.sendToPlayer(player, new PersonaCatalogPayload(
                    npc.getId(), npc.personaId(), PersonaRegistry.catalogText()));
        });
    }

    public static void handleSave(PersonaSavePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            AiNpcEntity npc = authorizedNpc(context, payload.entityId());
            if (npc == null || !(context.player() instanceof ServerPlayer player)) {
                return;
            }
            String json = payload.json();
            if (json == null || json.isBlank() || json.length() > MAX_JSON_CHARS) {
                player.sendSystemMessage(Component.translatable("message.ollamanpc.persona.save_invalid"));
                return;
            }
            Persona persona;
            try {
                persona = PersonaParser.parse(json);
            } catch (Exception e) {
                player.sendSystemMessage(Component.translatable("message.ollamanpc.persona.save_invalid"));
                return;
            }
            PersonaFiles.SaveResult result = PersonaFiles.save(persona);
            switch (result) {
                case OK -> {
                    player.sendSystemMessage(Component.translatable(
                            "message.ollamanpc.persona.saved", persona.displayName()));
                    if (payload.apply()) {
                        PersonaSwitch.apply(npc, PersonaFiles.sanitizeId(persona.id()));
                        player.sendSystemMessage(Component.translatable(
                                "command.ollamanpc.persona.set", npc.persona().displayName()));
                    }
                    PacketDistributor.sendToPlayer(player, new PersonaCatalogPayload(
                            npc.getId(), npc.personaId(), PersonaRegistry.catalogText()));
                }
                case BUILTIN_READONLY -> player.sendSystemMessage(Component.translatable(
                        "message.ollamanpc.persona.builtin_readonly"));
                case INVALID_ID -> player.sendSystemMessage(Component.translatable(
                        "message.ollamanpc.persona.save_invalid"));
                case IO_ERROR -> player.sendSystemMessage(Component.translatable(
                        "message.ollamanpc.persona.save_failed"));
            }
        });
    }

    private static AiNpcEntity authorizedNpc(IPayloadContext context, int entityId) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return null;
        }
        Entity entity = player.level().getEntity(entityId);
        if (!(entity instanceof AiNpcEntity npc)) {
            return null;
        }
        if (player.distanceTo(npc) > MAX_DISTANCE || !player.hasLineOfSight(npc)) {
            return null;
        }
        if (!CompanionTracker.tryAuthorize(player, npc)) {
            return null;
        }
        return npc;
    }

    private ServerPersonaHandler() {
    }
}
