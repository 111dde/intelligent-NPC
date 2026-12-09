package com.example.ollamanpc.network;

import com.example.ollamanpc.OllamaNpcMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Client -> Server: persist a persona JSON and optionally apply it.
 * Built-in ids are rejected server-side; save a copy with a new id instead.
 */
public record PersonaSavePayload(int entityId, String json, boolean apply)
        implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<PersonaSavePayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(OllamaNpcMod.MODID, "persona_save"));

    public static final StreamCodec<ByteBuf, PersonaSavePayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, PersonaSavePayload::entityId,
                    ByteBufCodecs.STRING_UTF8, PersonaSavePayload::json,
                    ByteBufCodecs.BOOL, PersonaSavePayload::apply,
                    PersonaSavePayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
