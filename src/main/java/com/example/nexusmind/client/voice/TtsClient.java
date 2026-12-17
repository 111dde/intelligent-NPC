package com.example.nexusmind.client.voice;

import com.example.nexusmind.ai.model.ModelHttp;
import com.example.nexusmind.ai.model.OpenAiCompatibleProvider;
import com.example.nexusmind.config.PlayerModelPrefs;
import com.google.gson.JsonObject;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/** OpenAI-compatible {@code /audio/speech}. Returns WAV bytes. */
public final class TtsClient {

    public static CompletableFuture<byte[]> synthesize(PlayerModelPrefs prefs, String text, String voiceId) {
        String base = prefs.resolvedTtsBaseUrl();
        if (base.isBlank() || text == null || text.isBlank()) {
            return CompletableFuture.failedFuture(new IllegalStateException("tts endpoint missing"));
        }
        String url = trimSlash(base) + "/audio/speech";
        String voice = voiceId == null || voiceId.isBlank() ? "alloy" : voiceId.trim();
        JsonObject body = new JsonObject();
        body.addProperty("model", prefs.ttsModel());
        body.addProperty("input", text);
        body.addProperty("voice", voice);
        body.addProperty("response_format", "wav");

        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(45))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8));
        String key = prefs.resolvedTtsApiKey();
        if (key != null && !key.isBlank()) {
            builder.header("Authorization", OpenAiCompatibleProvider.authorizationHeader(key));
        }
        return ModelHttp.CLIENT.sendAsync(builder.build(), HttpResponse.BodyHandlers.ofByteArray())
                .thenApply(response -> {
                    if (response.statusCode() < 200 || response.statusCode() >= 300) {
                        throw new IllegalStateException("tts http " + response.statusCode());
                    }
                    byte[] bytes = response.body();
                    if (bytes == null || bytes.length < 12) {
                        throw new IllegalStateException("tts empty body");
                    }
                    return bytes;
                });
    }

    private static String trimSlash(String url) {
        String out = url.trim();
        while (out.endsWith("/")) {
            out = out.substring(0, out.length() - 1);
        }
        return out;
    }

    private TtsClient() {
    }
}
