package com.example.ollamanpc.network;

import com.example.ollamanpc.OllamaNpcMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server -> Client: one finished NPC reply, for the dialogue panel to append. */
public record NpcReplyPayload(int entityId, String text) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<NpcReplyPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(OllamaNpcMod.MODID, "npc_reply"));

    public static final StreamCodec<ByteBuf, NpcReplyPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, NpcReplyPayload::entityId,
                    ByteBufCodecs.STRING_UTF8, NpcReplyPayload::text,
                    NpcReplyPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
