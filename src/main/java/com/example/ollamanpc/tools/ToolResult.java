package com.example.ollamanpc.tools;

/** Outcome of one gated tool call. {@code reasonKey} is a translation key. */
public record ToolResult(boolean ok, String speech, String reasonKey) {

    public static ToolResult success(String speech) {
        return new ToolResult(true, speech == null ? "" : speech, "");
    }

    public static ToolResult deny(String reasonKey) {
        return new ToolResult(false, "", reasonKey == null ? "message.ollamanpc.tool.denied" : reasonKey);
    }
}
