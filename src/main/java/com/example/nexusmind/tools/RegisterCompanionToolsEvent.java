package com.example.nexusmind.tools;

import net.neoforged.bus.api.Event;

/**
 * Fired on {@code NeoForge.EVENT_BUS} after builtin tools register.
 * Other mods listen and call {@link #register(CompanionTool)}.
 */
public final class RegisterCompanionToolsEvent extends Event {

    public void register(CompanionTool tool) {
        ToolRegistry.register(tool);
    }
}
