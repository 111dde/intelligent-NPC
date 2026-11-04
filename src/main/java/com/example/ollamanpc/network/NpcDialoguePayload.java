package com.example.ollamanpc.network;

import com.example.ollamanpc.OllamaNpcMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server -> Client: opens the dialogue panel with the conversation so far.
 * History is Gson JSON so multi-line replies survive the round trip intact.
 */
public record NpcDialoguePayload(int entityId, String historyJson) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<NpcDialoguePayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(OllamaNpcMod.MODID, "npc_dialogue"));

    public static final StreamCodec<ByteBuf, NpcDialoguePayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, NpcDialoguePayload::entityId,
                    ByteBufCodecs.STRING_UTF8, NpcDialoguePayload::historyJson,
                    NpcDialoguePayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
