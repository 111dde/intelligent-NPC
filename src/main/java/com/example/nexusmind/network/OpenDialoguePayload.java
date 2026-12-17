package com.example.nexusmind.network;

import com.example.nexusmind.NexusMindMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client -> Server: the player right-clicked an NPC and wants the dialogue panel. */
public record OpenDialoguePayload(int entityId) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<OpenDialoguePayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(NexusMindMod.MODID, "open_dialogue"));

    public static final StreamCodec<ByteBuf, OpenDialoguePayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, OpenDialoguePayload::entityId,
                    OpenDialoguePayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
