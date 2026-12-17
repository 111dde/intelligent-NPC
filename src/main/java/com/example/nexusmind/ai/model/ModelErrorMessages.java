package com.example.nexusmind.ai.model;

/** Translation keys for model failures. Pure strings — safe for unit tests. */
public final class ModelErrorMessages {

    public static String key(String providerId, ErrorKind kind) {
        if (kind == ErrorKind.UNREACHABLE && ProviderSettings.OLLAMA.equals(providerId)) {
            return "message.nexusmind.model.unreachable_local";
        }
        if (kind == ErrorKind.UNREACHABLE) {
            return "message.nexusmind.model.unreachable_cloud";
        }
        return switch (kind) {
            case AUTH -> "message.nexusmind.model.auth";
            case MISSING_KEY -> "message.nexusmind.model.missing_key";
            case CLOUD_DISABLED -> "message.nexusmind.model.cloud_disabled";
            case BAD_RESPONSE -> "message.nexusmind.model.bad_response";
            case HTTP -> "message.nexusmind.model.http";
            default -> "message.nexusmind.model.unknown";
        };
    }

    private ModelErrorMessages() {
    }
}
