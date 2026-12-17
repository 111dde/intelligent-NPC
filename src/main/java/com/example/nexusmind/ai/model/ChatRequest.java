package com.example.nexusmind.ai.model;

import com.example.nexusmind.ai.ChatTurn;

import java.time.Duration;
import java.util.List;

/** One model call. Providers map {@code jsonMode} themselves. */
public record ChatRequest(
        Purpose purpose,
        List<ChatTurn> messages,
        Duration timeout,
        int maxTokens,
        boolean jsonMode
) {
    public ChatRequest {
        messages = List.copyOf(messages == null ? List.of() : messages);
        timeout = timeout == null ? Duration.ofSeconds(30) : timeout;
        purpose = purpose == null ? Purpose.DIALOGUE : purpose;
        maxTokens = Math.max(0, maxTokens);
    }
}
