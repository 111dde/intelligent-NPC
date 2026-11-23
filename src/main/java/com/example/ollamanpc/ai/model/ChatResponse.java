package com.example.ollamanpc.ai.model;

public record ChatResponse(
        String text,
        String providerId,
        String model,
        long latencyMs,
        boolean ok,
        ErrorKind errorKind,
        String safeMessage
) {
    public ChatResponse {
        text = text == null ? "" : text;
        providerId = providerId == null ? "" : providerId;
        model = model == null ? "" : model;
        safeMessage = safeMessage == null ? "" : safeMessage;
    }

    public static ChatResponse success(String text, String providerId, String model, long latencyMs) {
        return new ChatResponse(text, providerId, model, latencyMs, true, null, "");
    }

    public static ChatResponse failure(String providerId, String model, ErrorKind kind, String safeMessage) {
        return new ChatResponse("", providerId, model, 0L, false,
                kind == null ? ErrorKind.UNKNOWN : kind, safeMessage);
    }

    public ChatResponse withLatency(long latencyMs) {
        return new ChatResponse(this.text, this.providerId, this.model, latencyMs,
                this.ok, this.errorKind, this.safeMessage);
    }
}
