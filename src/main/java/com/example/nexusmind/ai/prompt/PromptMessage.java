package com.example.nexusmind.ai.prompt;

/** One chat message in the assembled request. Roles match the provider: system / user / assistant. */
public record PromptMessage(String role, String content) {
}
