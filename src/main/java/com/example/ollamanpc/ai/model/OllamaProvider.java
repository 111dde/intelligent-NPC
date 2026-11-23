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
import java.util.concurrent.CompletableFuture;

/** Local Ollama `/api/chat`. JSON mode uses `format=json`. */
public final class OllamaProvider implements ModelProvider {

    public static final String ID = ProviderSettings.OLLAMA;

    private final String baseUrl;
    private final String model;

    public OllamaProvider(String baseUrl, String model) {
        this.baseUrl = stripSlash(baseUrl);
        this.model = model;
    }

    @Override
    public String id() {
        return ID;
    }

    public static JsonObject body(String model, Iterable<ChatTurn> messages, boolean jsonMode) {
        JsonObject body = new JsonObject();
        body.addProperty("model", model);
        body.addProperty("stream", false);
        if (jsonMode) {
            body.addProperty("format", "json");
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
                .getAsJsonObject("message")
                .get("content")
                .getAsString();
    }

    @Override
    public CompletableFuture<ChatResponse> chat(ChatRequest request) {
        JsonObject body = body(this.model, request.messages(), request.jsonMode());
        return post(this.baseUrl + "/api/chat", body.toString(), request, OllamaProvider::readContent);
    }

    @Override
    public CompletableFuture<ChatResponse> health() {
        return get(this.baseUrl + "/api/tags");
    }

    private CompletableFuture<ChatResponse> post(String url, String json, ChatRequest request,
                                                 ContentReader reader) {
        HttpRequest httpRequest;
        try {
            httpRequest = HttpRequest.newBuilder(URI.create(url))
                    .timeout(request.timeout())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                    .build();
        } catch (Exception e) {
            return CompletableFuture.completedFuture(
                    ChatResponse.failure(ID, this.model, ErrorKind.UNKNOWN, "bad url"));
        }
        long started = System.nanoTime();
        return ModelHttp.CLIENT.sendAsync(httpRequest, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .handle((response, error) -> finish(response, error, started, reader));
    }

    private CompletableFuture<ChatResponse> get(String url) {
        HttpRequest httpRequest;
        try {
            httpRequest = HttpRequest.newBuilder(URI.create(url))
                    .timeout(java.time.Duration.ofSeconds(10))
                    .GET()
                    .build();
        } catch (Exception e) {
            return CompletableFuture.completedFuture(
                    ChatResponse.failure(ID, this.model, ErrorKind.UNKNOWN, "bad url"));
        }
        long started = System.nanoTime();
        return ModelHttp.CLIENT.sendAsync(httpRequest, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .handle((response, error) -> finish(response, error, started, body -> "ok"));
    }

    private ChatResponse finish(HttpResponse<String> response, Throwable error, long started,
                                ContentReader reader) {
        long latency = (System.nanoTime() - started) / 1_000_000L;
        if (error != null) {
            return ChatResponse.failure(ID, this.model, ErrorKind.fromThrowable(error), "unreachable")
                    .withLatency(latency);
        }
        if (response.statusCode() != 200) {
            OllamaNpcMod.LOGGER.warn("[OllamaNPC] provider {} HTTP {} body {}",
                    ID, response.statusCode(), SecretRedactor.truncate(response.body(), 200));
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
