package com.example.ollamanpc.ai.memory;

import com.example.ollamanpc.ai.prompt.Mood;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class EpisodeScorerTest {

    @Test
    void giftQueryRanksGiftAboveOldWeather() {
        Episode weather = new Episode("1", 10, "chat", 0.9F, "很久以前聊过天气", "");
        Episode gift = new Episode("2", 20, "gift", 0.5F, "给过玫瑰", "");
        float weatherScore = EpisodeScorer.score(weather, "那朵花呢", 100L, 40.0F, Mood.CALM);
        float giftScore = EpisodeScorer.score(gift, "那朵花呢", 100L, 40.0F, Mood.CALM);
        assertTrue(giftScore > weatherScore);
    }

    @Test
    void fresherEpisodeScoresHigherWhenElseEqual() {
        Episode old = new Episode("1", 1, "chat", 0.5F, "玩家说要回家", "");
        Episode fresh = new Episode("2", 20_000, "chat", 0.5F, "玩家说要回家", "");
        float oldScore = EpisodeScorer.score(old, "回家", 24_000L, 40.0F, Mood.CALM);
        float freshScore = EpisodeScorer.score(fresh, "回家", 24_000L, 40.0F, Mood.CALM);
        assertTrue(freshScore > oldScore);
    }

    @Test
    void netherQueryBoostsNetherFact() {
        Episode nether = new Episode("1", 50, "chat", 0.4F, "玩家说自己要去下界", "");
        Episode other = new Episode("2", 50, "touch", 0.9F, "室外摸头", "");
        float netherScore = EpisodeScorer.score(nether, "下界准备好了吗", 60L, 40.0F, Mood.CALM);
        float otherScore = EpisodeScorer.score(other, "下界准备好了吗", 60L, 40.0F, Mood.CALM);
        assertTrue(netherScore > otherScore);
    }
}
