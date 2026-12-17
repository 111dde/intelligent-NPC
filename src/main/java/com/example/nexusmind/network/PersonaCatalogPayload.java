package com.example.nexusmind.network;

import com.example.nexusmind.NexusMindMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server -> Client: persona list plus the currently active id. */
public record PersonaCatalogPayload(int entityId, String activeId, String catalog)
        implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<PersonaCatalogPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(NexusMindMod.MODID, "persona_catalog"));

    public static final StreamCodec<ByteBuf, PersonaCatalogPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, PersonaCatalogPayload::entityId,
                    ByteBufCodecs.STRING_UTF8, PersonaCatalogPayload::activeId,
                    ByteBufCodecs.STRING_UTF8, PersonaCatalogPayload::catalog,
                    PersonaCatalogPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
