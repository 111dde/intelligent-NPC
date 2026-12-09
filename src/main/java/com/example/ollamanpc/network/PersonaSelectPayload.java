package com.example.ollamanpc.network;

import com.example.ollamanpc.OllamaNpcMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client -> Server: apply a registered persona by id. */
public record PersonaSelectPayload(int entityId, String personaId) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<PersonaSelectPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(OllamaNpcMod.MODID, "persona_select"));

    public static final StreamCodec<ByteBuf, PersonaSelectPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, PersonaSelectPayload::entityId,
                    ByteBufCodecs.STRING_UTF8, PersonaSelectPayload::personaId,
                    PersonaSelectPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
