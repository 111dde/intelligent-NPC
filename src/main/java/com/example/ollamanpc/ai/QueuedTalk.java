package com.example.ollamanpc.ai;

import java.util.UUID;

/** The single newest line waiting behind an in-flight request. Not saved. */
public record QueuedTalk(UUID playerId, String text, boolean event, String label) {
}
