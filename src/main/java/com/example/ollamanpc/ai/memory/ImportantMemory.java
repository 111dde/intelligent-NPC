package com.example.ollamanpc.ai.memory;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Player-facing lines. Debug dumps keep source and confidence elsewhere. */
public final class ImportantMemory {

    public static List<String> lines(List<String> places, List<RelationFact> facts, List<Episode> episodes) {
        Set<String> seen = new LinkedHashSet<>();
        if (places != null) {
            for (String place : places) {
                add(seen, place);
            }
        }
        if (facts != null) {
            for (RelationFact fact : facts) {
                if (RelationLedger.accept(fact)) {
                    add(seen, fact.text());
                }
            }
        }
        if (episodes != null) {
            for (Episode episode : episodes) {
                if (episode != null && important(episode)) {
                    add(seen, episode.text());
                }
            }
        }
        return List.copyOf(seen);
    }

    public static String join(List<String> lines) {
        if (lines == null || lines.isEmpty()) {
            return "";
        }
        return String.join("\n", lines);
    }

    private static boolean important(Episode episode) {
        return "gift".equals(episode.kind()) || episode.salience() >= 0.7F;
    }

    private static void add(Set<String> seen, String text) {
        if (text == null) {
            return;
        }
        String trimmed = text.trim();
        if (!trimmed.isBlank()) {
            seen.add(trimmed);
        }
    }

    private ImportantMemory() {
    }
}
