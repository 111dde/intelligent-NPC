package com.example.nexusmind.network;

import com.example.nexusmind.NexusMindMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client -> Server: the dialogue panel closed, so the session can flush facts. */
public record CloseDialoguePayload(int entityId) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<CloseDialoguePayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(NexusMindMod.MODID, "close_dialogue"));

    public static final StreamCodec<ByteBuf, CloseDialoguePayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, CloseDialoguePayload::entityId,
                    CloseDialoguePayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
