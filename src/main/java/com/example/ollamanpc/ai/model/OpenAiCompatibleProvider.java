package com.example.ollamanpc.ai.model;

import com.example.ollamanpc.OllamaNpcMod;
import com.example.ollamanpc.ai.ChatTurn;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/** OpenAI-style `/chat/completions`. The key is a header, never a log field. */
public final class OpenAiCompatibleProvider implements ModelProvider {

    public static final String ID = ProviderSettings.OPENAI;

    private final String baseUrl;
    private final String model;
    private final String apiKey;

    public OpenAiCompatibleProvider(String baseUrl, String model, String apiKey) {
        this.baseUrl = stripSlash(baseUrl);
        this.model = model;
        this.apiKey = apiKey == null ? "" : apiKey;
    }

    @Override
    public String id() {
        return ID;
    }

    public static String authorizationHeader(String apiKey) {
        return "Bearer " + (apiKey == null ? "" : apiKey);
    }

    public static JsonObject body(String model, Iterable<ChatTurn> messages, boolean jsonMode, int maxTokens) {
        JsonObject body = new JsonObject();
        body.addProperty("model", model);
        if (maxTokens > 0) {
            body.addProperty("max_tokens", maxTokens);
        }
        if (jsonMode) {
            JsonObject format = new JsonObject();
            format.addProperty("type", "json_object");
            body.add("response_format", format);
        }
        JsonArray array = new JsonArray();
        for (ChatTurn turn : messages) {
            JsonObject message = new JsonObject();
            message.addProperty("role", turn.role());
            message.addProperty("content", turn.content());
            array.add(message);
        }
        body.add("messages", array);
        return body;
    }

    public static String readContent(String json) {
        return JsonParser.parseString(json).getAsJsonObject()
                .getAsJsonArray("choices")
                .get(0).getAsJsonObject()
                .getAsJsonObject("message")
                .get("content")
                .getAsString();
    }

    @Override
    public CompletableFuture<ChatResponse> chat(ChatRequest request) {
        if (this.apiKey.isBlank()) {
            return CompletableFuture.completedFuture(
                    ChatResponse.failure(ID, this.model, ErrorKind.MISSING_KEY, "missing key"));
        }
        JsonObject body = body(this.model, request.messages(), request.jsonMode(), request.maxTokens());
        return send(this.baseUrl + "/chat/completions", request.timeout(), body.toString(),
                OpenAiCompatibleProvider::readContent);
    }

    @Override
    public CompletableFuture<ChatResponse> health() {
        if (this.apiKey.isBlank()) {
            return CompletableFuture.completedFuture(
                    ChatResponse.failure(ID, this.model, ErrorKind.MISSING_KEY, "missing key"));
        }
        return send(this.baseUrl + "/models", Duration.ofSeconds(10), null, body -> "ok");
    }

    private CompletableFuture<ChatResponse> send(String url, Duration timeout, String json,
                                                 ContentReader reader) {
        HttpRequest httpRequest;
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url))
                    .timeout(timeout)
                    .header("Authorization", authorizationHeader(this.apiKey));
            if (json == null) {
                httpRequest = builder.GET().build();
            } else {
                httpRequest = builder
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                        .build();
            }
        } catch (Exception e) {
            return CompletableFuture.completedFuture(
                    ChatResponse.failure(ID, this.model, ErrorKind.UNKNOWN, "bad url"));
        }
        long started = System.nanoTime();
        return ModelHttp.CLIENT.sendAsync(httpRequest, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .handle((response, error) -> finish(response, error, started, reader));
    }

    private ChatResponse finish(HttpResponse<String> response, Throwable error, long started,
                                ContentReader reader) {
        long latency = (System.nanoTime() - started) / 1_000_000L;
        if (error != null) {
            return ChatResponse.failure(ID, this.model, ErrorKind.fromThrowable(error), "unreachable")
                    .withLatency(latency);
        }
        if (response.statusCode() != 200) {
            String logged = SecretRedactor.redact(SecretRedactor.truncate(response.body(), 200), this.apiKey);
            OllamaNpcMod.LOGGER.warn("[OllamaNPC] provider {} HTTP {} body {}",
                    ID, response.statusCode(), logged);
            return ChatResponse.failure(ID, this.model, ErrorKind.fromStatus(response.statusCode()),
                    "HTTP " + response.statusCode()).withLatency(latency);
        }
        try {
            return ChatResponse.success(reader.read(response.body()), ID, this.model, latency);
        } catch (Exception e) {
            return ChatResponse.failure(ID, this.model, ErrorKind.BAD_RESPONSE, "bad response")
                    .withLatency(latency);
        }
    }

    private static String stripSlash(String url) {
        if (url == null) {
            return "";
        }
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    @FunctionalInterface
    private interface ContentReader {
        String read(String body);
    }
}
