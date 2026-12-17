package com.example.nexusmind.ai.prompt;

import com.example.nexusmind.ai.memory.Episode;
import com.example.nexusmind.ai.memory.WorldSnapshot;

import java.util.List;

/** Everything the assembler needs. No Minecraft types. */
public record PromptContext(
        String personaPrompt,
        float affinity,
        Mood mood,
        String relation,
        List<Episode> episodic,
        int recallK,
        WorldSnapshot snapshot,
        List<PromptMessage> history,
        int maxChars,
        List<String> knownFacts,
        String query,
        long nowTick,
        String toolHint
) {
    public PromptContext(
            String personaPrompt,
            float affinity,
            Mood mood,
            String relation,
            List<Episode> episodic,
            int recallK,
            WorldSnapshot snapshot,
            List<PromptMessage> history,
            int maxChars,
            List<String> knownFacts) {
        this(personaPrompt, affinity, mood, relation, episodic, recallK, snapshot, history,
                maxChars, knownFacts, "", 0L, "");
    }

    public PromptContext(
            String personaPrompt,
            float affinity,
            Mood mood,
            String relation,
            List<Episode> episodic,
            int recallK,
            WorldSnapshot snapshot,
            List<PromptMessage> history,
            int maxChars,
            List<String> knownFacts,
            String query,
            long nowTick) {
        this(personaPrompt, affinity, mood, relation, episodic, recallK, snapshot, history,
                maxChars, knownFacts, query, nowTick, "");
    }

    public PromptContext {
        personaPrompt = personaPrompt == null ? "" : personaPrompt;
        relation = relation == null ? "" : relation;
        episodic = List.copyOf(episodic == null ? List.of() : episodic);
        history = List.copyOf(history == null ? List.of() : history);
        knownFacts = List.copyOf(knownFacts == null ? List.of() : knownFacts);
        snapshot = snapshot == null ? WorldSnapshot.empty() : snapshot;
        mood = mood == null ? Mood.CALM : mood;
        recallK = Math.max(0, recallK);
        maxChars = Math.max(1, maxChars);
        query = query == null ? "" : query;
        toolHint = toolHint == null ? "" : toolHint;
    }
}
