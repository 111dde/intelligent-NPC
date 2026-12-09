package com.example.ollamanpc.network;

import com.example.ollamanpc.OllamaNpcMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client -> Server: open the persona picker for this companion. */
public record PersonaCatalogRequestPayload(int entityId) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<PersonaCatalogRequestPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(OllamaNpcMod.MODID, "persona_catalog_request"));

    public static final StreamCodec<ByteBuf, PersonaCatalogRequestPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, PersonaCatalogRequestPayload::entityId,
                    PersonaCatalogRequestPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
