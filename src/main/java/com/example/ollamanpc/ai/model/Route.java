package com.example.ollamanpc.ai.model;

/**
 * The chosen endpoint. {@code apiKey} stays in memory for the request header
 * and must not be written into {@link #logLine}.
 */
public record Route(
        String providerId,
        String baseUrl,
        String model,
        String apiKey,
        ErrorKind error
) {
    public Route {
        providerId = providerId == null ? "" : providerId;
        baseUrl = baseUrl == null ? "" : baseUrl;
        model = model == null ? "" : model;
        apiKey = apiKey == null ? "" : apiKey;
    }

    public boolean ok() {
        return this.error == null;
    }

    public static Route failure(String providerId, ErrorKind error) {
        return new Route(providerId, "", "", "", error);
    }

    public String logLine(Purpose purpose, long latencyMs) {
        return logLine(purpose, latencyMs, false);
    }

    public String logLine(Purpose purpose, long latencyMs, boolean fallbackUsed) {
        return "purpose=" + purpose.id()
                + " provider=" + this.providerId
                + " model=" + this.model
                + " latency=" + latencyMs
                + " fallbackUsed=" + fallbackUsed;
    }
}
