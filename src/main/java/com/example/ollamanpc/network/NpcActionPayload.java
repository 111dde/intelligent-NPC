package com.example.ollamanpc.network;

import com.example.ollamanpc.OllamaNpcMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client -> Server: the player pressed an interaction button in the dialogue panel. */
public record NpcActionPayload(int entityId, String action) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<NpcActionPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(OllamaNpcMod.MODID, "npc_action"));

    public static final StreamCodec<ByteBuf, NpcActionPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, NpcActionPayload::entityId,
                    ByteBufCodecs.STRING_UTF8, NpcActionPayload::action,
                    NpcActionPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
