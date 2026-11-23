package com.example.ollamanpc.ai.prompt;

import java.util.List;

public record AssembledPrompt(String system, List<PromptMessage> history, int totalChars) {
    public AssembledPrompt {
        system = system == null ? "" : system;
        history = List.copyOf(history == null ? List.of() : history);
    }
}
