package com.example.nexusmind.network;

import com.example.nexusmind.NexusMindMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server → Client: final spoken line for optional TTS.
 * Text display still goes through {@link NpcReplyPayload} / chat announce.
 * Audio is synthesized on the client; the server never sends audio bytes.
 */
public record NpcSpeechPayload(int entityId, String text, String voiceId) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<NpcSpeechPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(NexusMindMod.MODID, "npc_speech"));

    public static final StreamCodec<ByteBuf, NpcSpeechPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, NpcSpeechPayload::entityId,
                    ByteBufCodecs.STRING_UTF8, NpcSpeechPayload::text,
                    ByteBufCodecs.STRING_UTF8, NpcSpeechPayload::voiceId,
                    NpcSpeechPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
