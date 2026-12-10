package com.example.ollamanpc.ai.memory;

import com.example.ollamanpc.ai.ChatTurn;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Rule-based facts. Prefer event-triggered writers; session-end is a sweep.
 * No model call — model text must not become high-confidence facts elsewhere.
 */
public final class FactExtractor {

    public static List<Episode> fromSession(List<ChatTurn> turns, int fromIndex,
                                            long createdTick, String playerUuid) {
        List<Episode> out = new ArrayList<>();
        if (turns == null || fromIndex >= turns.size()) {
            return out;
        }
        int start = Math.max(0, fromIndex);
        for (int i = start; i < turns.size(); i++) {
            ChatTurn turn = turns.get(i);
            if (!"user".equals(turn.role()) || turn.event()) {
                continue;
            }
            fromUserChat(turn.content(), createdTick, playerUuid).ifPresent(out::add);
        }
        return out;
    }

    /** Immediate extract for one player chat line (event-triggered path). */
    public static Optional<Episode> fromUserChat(String text, long createdTick, String playerUuid) {
        String fact = factFromChat(text);
        if (fact == null) {
            return Optional.empty();
        }
        return Optional.of(new Episode(
                UUID.randomUUID().toString(),
                createdTick,
                "chat",
                0.8F,
                Episode.clip(fact),
                playerUuid == null ? "" : playerUuid));
    }

    public static Episode fromPlaceRevisit(String label, long createdTick, String playerUuid) {
        String place = label == null || label.isBlank() ? "这里" : label.trim();
        return new Episode(
                UUID.randomUUID().toString(),
                createdTick,
                "place",
                0.75F,
                Episode.clip("你们又来到了" + place),
                playerUuid == null ? "" : playerUuid);
    }

    static String factFromChat(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String lower = text.toLowerCase(Locale.ROOT);
        if (containsAny(text, "下界", "地狱") || lower.contains("nether")) {
            return "玩家说自己要去下界";
        }
        if (containsAny(text, "末地") || lower.contains("the end") || looksLikeEnd(lower)) {
            return "玩家说自己要去末地";
        }
        if (containsAny(text, "回家", "回家里")) {
            return "玩家说要回家";
        }
        return null;
    }

    private static boolean looksLikeEnd(String lower) {
        return lower.contains("end") && (lower.contains("go") || lower.contains("去"));
    }

    private static boolean containsAny(String text, String... needles) {
        for (String needle : needles) {
            if (text.contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private FactExtractor() {
    }
}
