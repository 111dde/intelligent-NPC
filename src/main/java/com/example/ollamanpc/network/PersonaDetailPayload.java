package com.example.ollamanpc.network;

import com.example.ollamanpc.OllamaNpcMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server -> Client: one persona JSON for the edit screen. */
public record PersonaDetailPayload(int entityId, String json, boolean builtin)
        implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<PersonaDetailPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(OllamaNpcMod.MODID, "persona_detail"));

    public static final StreamCodec<ByteBuf, PersonaDetailPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, PersonaDetailPayload::entityId,
                    ByteBufCodecs.STRING_UTF8, PersonaDetailPayload::json,
                    ByteBufCodecs.BOOL, PersonaDetailPayload::builtin,
                    PersonaDetailPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
