package com.example.ollamanpc.persona;

/**
 * A single NPC personality: what it is called and how it is told to behave.
 * The prompt becomes the "system" message of every request.
 */
public record Persona(String id, String displayName, String prompt) {
}
