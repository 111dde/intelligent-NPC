package com.example.nexusmind.ai.model;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Java's HTTP client aborts when a dependent of {@code sendAsync} is cancelled.
 * A separate chain future is not a dependent, so cancelling it leaves the socket up.
 */
class HttpCancelTest {

    @Test
    void cancellingTheHttpFutureAbortsTheSocket() throws Exception {
        assertEquals("eof", observe("http"));
    }

    @Test
    void cancellingAnUnrelatedFutureLeavesTheSocketOpen() throws Exception {
        assertEquals("still-open", observe("chain"));
    }

    private static String observe(String mode) throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            CountDownLatch ready = new CountDownLatch(1);
            AtomicReference<String> seen = new AtomicReference<>("holding");
            Thread acceptor = new Thread(() -> hold(server, ready, seen));
            acceptor.setDaemon(true);
            acceptor.start();
            HttpClient client = HttpClient.newBuilder()
                    .version(HttpClient.Version.HTTP_1_1)
                    .connectTimeout(Duration.ofSeconds(10))
                    .build();
            HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.getLocalPort() + "/api/chat"))
                    .timeout(Duration.ofSeconds(30))
                    .POST(HttpRequest.BodyPublishers.ofString("{\"a\":1}"))
                    .build();
            CompletableFuture<HttpResponse<String>> raw = client.sendAsync(request, HttpResponse.BodyHandlers.ofString());
            CompletableFuture<HttpResponse<String>> http = raw.handle((response, error) -> response).thenApply(response -> response);
            CompletableFuture<String> chain = new CompletableFuture<>();
            if (!ready.await(2, TimeUnit.SECONDS)) {
                return "never-ready";
            }
            if ("http".equals(mode)) {
                http.cancel(true);
            } else {
                chain.cancel(true);
            }
            acceptor.join(1500);
            return seen.get();
        }
    }

    private static void hold(ServerSocket server, CountDownLatch ready, AtomicReference<String> seen) {
        try (Socket socket = server.accept()) {
            socket.setSoTimeout(2000);
            InputStream in = socket.getInputStream();
            StringBuilder head = new StringBuilder();
            while (!head.toString().contains("\r\n\r\n")) {
                int b = in.read();
                if (b < 0) {
                    seen.set("eof-header");
                    return;
                }
                head.append((char) b);
            }
            int length = 0;
            for (String line : head.toString().split("\r\n")) {
                if (line.toLowerCase().startsWith("content-length:")) {
                    length = Integer.parseInt(line.substring(15).trim());
                }
            }
            for (int i = 0; i < length; i++) {
                if (in.read() < 0) {
                    seen.set("eof-body");
                    return;
                }
            }
            ready.countDown();
            socket.setSoTimeout(800);
            try {
                int b = in.read();
                seen.set(b < 0 ? "eof" : "extra-byte");
            } catch (SocketTimeoutException timeout) {
                seen.set("still-open");
            }
        } catch (Exception e) {
            seen.set("err");
        }
    }
}
