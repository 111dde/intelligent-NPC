package com.example.ollamanpc.ai.model;

/** Translation keys for model failures. Pure strings — safe for unit tests. */
public final class ModelErrorMessages {

    public static String key(String providerId, ErrorKind kind) {
        if (kind == ErrorKind.UNREACHABLE && ProviderSettings.OLLAMA.equals(providerId)) {
            return "message.ollamanpc.model.unreachable_local";
        }
        if (kind == ErrorKind.UNREACHABLE) {
            return "message.ollamanpc.model.unreachable_cloud";
        }
        return switch (kind) {
            case AUTH -> "message.ollamanpc.model.auth";
            case MISSING_KEY -> "message.ollamanpc.model.missing_key";
            case CLOUD_DISABLED -> "message.ollamanpc.model.cloud_disabled";
            case BAD_RESPONSE -> "message.ollamanpc.model.bad_response";
            case HTTP -> "message.ollamanpc.model.http";
            default -> "message.ollamanpc.model.unknown";
        };
    }

    private ModelErrorMessages() {
    }
}
