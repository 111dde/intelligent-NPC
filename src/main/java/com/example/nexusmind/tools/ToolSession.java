package com.example.nexusmind.tools;

import com.example.nexusmind.entity.AiNpcEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Live Minecraft handles for tools that need the world. Unit tests may pass nulls;
 * those tools should deny or no-op without crashing.
 */
public record ToolSession(ServerPlayer player, AiNpcEntity npc, ServerLevel level) {

    public boolean live() {
        return player != null && npc != null && level != null && !level.isClientSide();
    }
}
