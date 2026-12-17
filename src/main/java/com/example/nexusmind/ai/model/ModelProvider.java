package com.example.nexusmind.ai.model;

import java.util.concurrent.CompletableFuture;

public interface ModelProvider {

    String id();

    CompletableFuture<ChatResponse> chat(ChatRequest request);

    CompletableFuture<ChatResponse> health();
}
