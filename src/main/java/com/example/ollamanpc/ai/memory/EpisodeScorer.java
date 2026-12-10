package com.example.ollamanpc.ai.memory;

import com.example.ollamanpc.ai.behavior.RelationStage;
import com.example.ollamanpc.ai.prompt.Mood;

import java.util.Locale;

/**
 * Composite recall score: {@code w_s S + w_r R + w_t T + w_c C}.
 * Relevance is rule/keyword based — no embeddings.
 */
public final class EpisodeScorer {

    public static final float W_S = 0.25F;
    public static final float W_R = 0.40F;
    public static final float W_T = 0.20F;
    public static final float W_C = 0.15F;

    /** One Minecraft day in ticks — used for freshness decay. */
    public static final long DAY_TICKS = 24_000L;

    public static float score(Episode episode, String query, long nowTick,
                              float affinity, Mood mood) {
        if (episode == null) {
            return 0.0F;
        }
        float s = clamp01(episode.salience());
        float r = relevance(episode, query);
        float t = freshness(episode.createdTick(), nowTick);
        float c = contextLink(episode, affinity, mood);
        return W_S * s + W_R * r + W_T * t + W_C * c;
    }

    static float relevance(Episode episode, String query) {
        String text = episode.text() == null ? "" : episode.text();
        String kind = episode.kind() == null ? "" : episode.kind();
        if (query == null || query.isBlank()) {
            return kindBoost(kind) * 0.35F;
        }
        String q = query.toLowerCase(Locale.ROOT);
        String hay = text.toLowerCase(Locale.ROOT);
        float score = 0.0F;
        if (overlap(q, hay)) {
            score += 0.45F;
        }
        if (mentionsGift(q) && ("gift".equals(kind) || hay.contains("给过") || hay.contains("玫瑰")
                || hay.contains("花"))) {
            score += 0.55F;
        }
        if (mentionsPlace(q) && (hay.contains("来到") || hay.contains("地方") || hay.contains("下界")
                || hay.contains("末地") || hay.contains("家"))) {
            score += 0.40F;
        }
        if (mentionsHome(q) && hay.contains("回家")) {
            score += 0.55F;
        }
        if (mentionsNether(q) && (hay.contains("下界") || hay.contains("地狱"))) {
            score += 0.60F;
        }
        if (mentionsTouch(q) && "touch".equals(kind)) {
            score += 0.35F;
        }
        return clamp01(score);
    }

    static float freshness(long createdTick, long nowTick) {
        if (nowTick <= 0L) {
            return 0.5F;
        }
        long age = Math.max(0L, nowTick - createdTick);
        return clamp01(1.0F - (age / (float) (DAY_TICKS * 3L)));
    }

    static float contextLink(Episode episode, float affinity, Mood mood) {
        String kind = episode.kind() == null ? "" : episode.kind();
        String text = episode.text() == null ? "" : episode.text();
        float score = 0.2F;
        RelationStage.Id stage = RelationStage.of(affinity);
        if (stage == RelationStage.Id.TRUSTED || stage == RelationStage.Id.CLOSE) {
            if ("gift".equals(kind) || "touch".equals(kind) || text.contains("给过")) {
                score += 0.35F;
            }
        }
        if (mood == Mood.COMBAT_ALERT && ("touch".equals(kind) || text.contains("战斗"))) {
            score += 0.40F;
        }
        if (mood == Mood.UNEASY && (text.contains("离开") || text.contains("回来"))) {
            score += 0.30F;
        }
        if ("persona".equals(kind)) {
            score += 0.15F;
        }
        return clamp01(score);
    }

    private static float kindBoost(String kind) {
        return switch (kind) {
            case "gift" -> 0.8F;
            case "chat" -> 0.6F;
            case "place" -> 0.7F;
            case "touch" -> 0.4F;
            case "persona" -> 0.5F;
            default -> 0.3F;
        };
    }

    private static boolean overlap(String query, String hay) {
        if (hay.isBlank()) {
            return false;
        }
        for (String token : query.split("[\\s,，。！？、]+")) {
            if (token.length() >= 2 && hay.contains(token)) {
                return true;
            }
        }
        return false;
    }

    private static boolean mentionsGift(String q) {
        return q.contains("花") || q.contains("礼物") || q.contains("给") || q.contains("送")
                || q.contains("gift") || q.contains("rose");
    }

    private static boolean mentionsPlace(String q) {
        return q.contains("这里") || q.contains("地方") || q.contains("来过") || q.contains("记得");
    }

    private static boolean mentionsHome(String q) {
        return q.contains("回家") || q.contains("家里") || q.contains("home");
    }

    private static boolean mentionsNether(String q) {
        return q.contains("下界") || q.contains("地狱") || q.contains("nether");
    }

    private static boolean mentionsTouch(String q) {
        return q.contains("摸") || q.contains("拉手") || q.contains("碰");
    }

    private static float clamp01(float value) {
        if (value < 0.0F) {
            return 0.0F;
        }
        if (value > 1.0F) {
            return 1.0F;
        }
        return value;
    }

    private EpisodeScorer() {
    }
}
