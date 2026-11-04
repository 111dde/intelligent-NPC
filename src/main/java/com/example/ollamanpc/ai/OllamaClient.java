package com.example.ollamanpc.ai;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Asynchronous Ollama client.
 *
 * THREADING: the sendAsync callbacks run on the daemon pool below. Callers MUST
 * hop back to the server thread with server.execute(...) before touching the
 * world. Never call .get()/.join() from a server thread - that deadlocks the server.
 */
public final class OllamaClient {

    public static final OllamaClient INSTANCE = new OllamaClient();

    private final ExecutorService executor = Executors.newFixedThreadPool(4, runnable -> {
        Thread thread = new Thread(runnable, "ollamanpc-http");
        thread.setDaemon(true);
        return thread;
    });

    private final HttpClient http = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(10))
            .executor(executor)
            .build();

    private final Gson gson = new Gson();

    /** Returns immediately; never blocks the calling thread. */
    public CompletableFuture<String> chat(String baseUrl, String model,
                                          List<ChatTurn> turns, Duration timeout) {
        JsonObject body = new JsonObject();
        body.addProperty("model", model);
        body.addProperty("stream", false);

        JsonArray messages = new JsonArray();
        for (ChatTurn turn : turns) {
            JsonObject message = new JsonObject();
            message.addProperty("role", turn.role());
            message.addProperty("content", turn.content());
            messages.add(message);
        }
        body.add("messages", messages);

        HttpRequest request;
        try {
            request = HttpRequest.newBuilder(URI.create(baseUrl + "/api/chat"))
                    .timeout(timeout)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(gson.toJson(body), StandardCharsets.UTF_8))
                    .build();
        } catch (Exception e) {
            return CompletableFuture.failedFuture(e);
        }

        return http.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .thenApply(response -> {
                    if (response.statusCode() != 200) {
                        throw new CompletionException(new IOException(
                                "Ollama HTTP " + response.statusCode() + ": " + response.body()));
                    }
                    JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
                    return json.getAsJsonObject("message").get("content").getAsString();
                });
    }

    private OllamaClient() {
    }
}
