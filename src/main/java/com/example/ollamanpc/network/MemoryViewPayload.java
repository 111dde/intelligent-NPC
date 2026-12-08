package com.example.ollamanpc.network;

import com.example.ollamanpc.OllamaNpcMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server -> Client: important memories for the open dialogue panel. */
public record MemoryViewPayload(int entityId, String text) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<MemoryViewPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(OllamaNpcMod.MODID, "memory_view"));

    public static final StreamCodec<ByteBuf, MemoryViewPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, MemoryViewPayload::entityId,
                    ByteBufCodecs.STRING_UTF8, MemoryViewPayload::text,
                    MemoryViewPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
