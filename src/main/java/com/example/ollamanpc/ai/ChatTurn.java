package com.example.ollamanpc.ai;

/** One message in a conversation. Role is system / user / assistant. */
public record ChatTurn(String role, String content) {
}
