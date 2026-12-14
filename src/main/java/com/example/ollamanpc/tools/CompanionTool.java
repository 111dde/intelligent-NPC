package com.example.ollamanpc.tools;

import java.util.Map;

/**
 * Named capability other mods (or builtins) register on the server bus.
 * Missing optional dependencies should report {@link #available()} false so
 * {@link ToolRegistry} can skip them without requiring the other jar.
 */
public interface CompanionTool {

    String id();

    String description();

    /** When false the tool is omitted from the prompt whitelist. */
    default boolean available() {
        return true;
    }

    /** Allowed argument keys. Empty means the call must carry no arguments. */
    default java.util.Set<String> allowedArgs() {
        return java.util.Set.of();
    }

    ToolResult execute(ToolContext ctx, Map<String, String> args);
}
