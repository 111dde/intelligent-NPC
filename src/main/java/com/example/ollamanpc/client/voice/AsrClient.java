package com.example.ollamanpc.client.voice;

import com.example.ollamanpc.ai.model.ModelHttp;
import com.example.ollamanpc.ai.model.OpenAiCompatibleProvider;
import com.example.ollamanpc.config.PlayerModelPrefs;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** OpenAI-compatible {@code /audio/transcriptions}. */
public final class AsrClient {

    public static CompletableFuture<String> transcribe(PlayerModelPrefs prefs, byte[] wav) {
        String base = prefs.resolvedAsrBaseUrl();
        if (base.isBlank() || wav == null || wav.length == 0) {
            return CompletableFuture.failedFuture(new IllegalStateException("asr endpoint missing"));
        }
        String boundary = "----ollamanpc" + UUID.randomUUID().toString().replace("-", "");
        byte[] body = multipart(boundary, prefs.asrModel(), wav);
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(trimSlash(base) + "/audio/transcriptions"))
                .timeout(Duration.ofSeconds(60))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body));
        String key = prefs.resolvedAsrApiKey();
        if (key != null && !key.isBlank()) {
            builder.header("Authorization", OpenAiCompatibleProvider.authorizationHeader(key));
        }
        return ModelHttp.CLIENT.sendAsync(builder.build(), HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> {
                    if (response.statusCode() < 200 || response.statusCode() >= 300) {
                        throw new IllegalStateException("asr http " + response.statusCode());
                    }
                    return parseText(response.body());
                });
    }

    static String parseText(String body) {
        if (body == null || body.isBlank()) {
            return "";
        }
        String trimmed = body.trim();
        if (trimmed.startsWith("{")) {
            JsonObject json = JsonParser.parseString(trimmed).getAsJsonObject();
            if (json.has("text") && !json.get("text").isJsonNull()) {
                return json.get("text").getAsString().trim();
            }
        }
        return trimmed;
    }

    private static byte[] multipart(String boundary, String model, byte[] wav) {
        String preamble = "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"model\"\r\n\r\n"
                + model + "\r\n"
                + "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"file\"; filename=\"speech.wav\"\r\n"
                + "Content-Type: audio/wav\r\n\r\n";
        String end = "\r\n--" + boundary + "--\r\n";
        byte[] head = preamble.getBytes(StandardCharsets.UTF_8);
        byte[] tail = end.getBytes(StandardCharsets.UTF_8);
        byte[] all = new byte[head.length + wav.length + tail.length];
        System.arraycopy(head, 0, all, 0, head.length);
        System.arraycopy(wav, 0, all, head.length, wav.length);
        System.arraycopy(tail, 0, all, head.length + wav.length, tail.length);
        return all;
    }

    private static String trimSlash(String url) {
        String out = url.trim();
        while (out.endsWith("/")) {
            out = out.substring(0, out.length() - 1);
        }
        return out;
    }

    private AsrClient() {
    }
}
