package com.example.ollamanpc.network;

import com.example.ollamanpc.OllamaNpcMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server -> Client: play a one-shot reaction animation on this NPC. */
public record NpcReactionPayload(int entityId, String reaction) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<NpcReactionPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(OllamaNpcMod.MODID, "npc_reaction"));

    public static final StreamCodec<ByteBuf, NpcReactionPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, NpcReactionPayload::entityId,
                    ByteBufCodecs.STRING_UTF8, NpcReactionPayload::reaction,
                    NpcReactionPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
