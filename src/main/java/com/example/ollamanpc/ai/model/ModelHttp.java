package com.example.ollamanpc.ai.model;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Shared HTTP pool. Callbacks run here; callers must hop back to the server
 * thread before touching the world. Never join a future from the server thread.
 */
public final class ModelHttp {

    public static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(4, runnable -> {
        Thread thread = new Thread(runnable, "ollamanpc-http");
        thread.setDaemon(true);
        return thread;
    });

    public static final HttpClient CLIENT = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(10))
            .executor(EXECUTOR)
            .build();

    private ModelHttp() {
    }
}
