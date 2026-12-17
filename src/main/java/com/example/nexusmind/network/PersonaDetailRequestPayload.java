package com.example.nexusmind.network;

import com.example.nexusmind.NexusMindMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client -> Server: ask for one persona JSON to edit or copy. */
public record PersonaDetailRequestPayload(int entityId, String personaId)
        implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<PersonaDetailRequestPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(NexusMindMod.MODID, "persona_detail_request"));

    public static final StreamCodec<ByteBuf, PersonaDetailRequestPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, PersonaDetailRequestPayload::entityId,
                    ByteBufCodecs.STRING_UTF8, PersonaDetailRequestPayload::personaId,
                    PersonaDetailRequestPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
