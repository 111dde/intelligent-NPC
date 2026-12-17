package com.example.nexusmind.persona;

import java.util.List;

/**
 * A single NPC personality. Extra fields are reserved for later weeks
 * (canned lines, TTS voice, gift tastes) and may be empty now.
 */
public record Persona(
        String id,
        String displayName,
        String prompt,
        int maxChars,
        String voiceId,
        List<CannedLine> canned,
        List<String> likedItems,
        List<String> dislikedItems
) {
    public Persona(String id, String displayName, String prompt) {
        this(id, displayName, prompt, 0, "", List.of(), List.of(), List.of());
    }

    public Persona {
        id = id == null ? "" : id;
        displayName = displayName == null ? id : displayName;
        prompt = prompt == null ? "" : prompt;
        maxChars = Math.max(0, maxChars);
        voiceId = voiceId == null ? "" : voiceId;
        canned = List.copyOf(canned == null ? List.of() : canned);
        likedItems = List.copyOf(likedItems == null ? List.of() : likedItems);
        dislikedItems = List.copyOf(dislikedItems == null ? List.of() : dislikedItems);
    }

    public record CannedLine(String mood, String line) {
        public CannedLine {
            mood = mood == null ? "" : mood;
            line = line == null ? "" : line;
        }
    }
}
