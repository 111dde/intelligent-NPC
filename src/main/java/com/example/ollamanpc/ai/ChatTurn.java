package com.example.ollamanpc.ai;

/** One message in a conversation. Role is system / user / assistant. */
public record ChatTurn(String role, String content, String kind) {

    public static final String KIND_CHAT = "chat";
    public static final String KIND_EVENT = "event";

    public ChatTurn(String role, String content) {
        this(role, content, KIND_CHAT);
    }

    public ChatTurn {
        role = role == null ? "user" : role;
        content = content == null ? "" : content;
        kind = (kind == null || kind.isBlank()) ? KIND_CHAT : kind;
    }

    public boolean event() {
        return KIND_EVENT.equals(this.kind);
    }
}
