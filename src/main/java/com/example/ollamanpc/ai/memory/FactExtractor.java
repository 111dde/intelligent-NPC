package com.example.ollamanpc.ai.memory;

import com.example.ollamanpc.ai.ChatTurn;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Rule-based facts from a finished session. No model call: a later week may
 * add a short summarize prompt on top of this.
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
            String fact = factFromChat(turn.content());
            if (fact == null) {
                continue;
            }
            out.add(new Episode(
                    UUID.randomUUID().toString(),
                    createdTick,
                    "chat",
                    0.8F,
                    Episode.clip(fact),
                    playerUuid == null ? "" : playerUuid));
        }
        return out;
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
