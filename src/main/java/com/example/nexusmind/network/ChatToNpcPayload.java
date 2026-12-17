package com.example.nexusmind.network;

import com.example.nexusmind.NexusMindMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client -> Server: the player spoke to the NPC his crosshair was pointing at. */
public record ChatToNpcPayload(int entityId, String message) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<ChatToNpcPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(NexusMindMod.MODID, "chat_to_npc"));

    public static final StreamCodec<ByteBuf, ChatToNpcPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, ChatToNpcPayload::entityId,
                    ByteBufCodecs.STRING_UTF8, ChatToNpcPayload::message,
                    ChatToNpcPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
