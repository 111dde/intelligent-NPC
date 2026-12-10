package com.example.ollamanpc.ai.memory;

import com.example.ollamanpc.ai.ChatTurn;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FactExtractorTest {

    @Test
    void extractsNetherPlanFromChat() {
        List<ChatTurn> turns = List.of(
                new ChatTurn("user", "你好"),
                new ChatTurn("assistant", "嗯。"),
                new ChatTurn("user", "我等下去下界"));
        List<Episode> facts = FactExtractor.fromSession(turns, 0, 100L, "player");
        assertEquals(1, facts.size());
        assertEquals("玩家说自己要去下界", facts.get(0).text());
    }

    @Test
    void ignoresEventTurns() {
        List<ChatTurn> turns = List.of(
                new ChatTurn("user", "（玩家把花送给了你）我要去下界", ChatTurn.KIND_EVENT));
        assertTrue(FactExtractor.fromSession(turns, 0, 1L, "").isEmpty());
    }

    @Test
    void skipsTurnsBeforeSessionStart() {
        List<ChatTurn> turns = List.of(
                new ChatTurn("user", "我要去下界"),
                new ChatTurn("user", "今天天气不错"));
        assertTrue(FactExtractor.fromSession(turns, 1, 1L, "").isEmpty());
    }

    @Test
    void extractsEndAndHome() {
        List<Episode> facts = FactExtractor.fromSession(List.of(
                new ChatTurn("user", "I will go to the end"),
                new ChatTurn("user", "先回家")), 0, 3L, "p");
        assertEquals(2, facts.size());
        assertEquals("玩家说自己要去末地", facts.get(0).text());
        assertEquals("玩家说要回家", facts.get(1).text());
    }

    @Test
    void eventTriggeredSingleChat() {
        var episode = FactExtractor.fromUserChat("我等下去下界", 12L, "p");
        assertTrue(episode.isPresent());
        assertEquals("玩家说自己要去下界", episode.get().text());
        assertEquals("chat", episode.get().kind());
    }

    @Test
    void placeRevisitFact() {
        Episode episode = FactExtractor.fromPlaceRevisit("村庄", 5L, "p");
        assertEquals("place", episode.kind());
        assertTrue(episode.text().contains("村庄"));
    }

    @Test
    void fullHistoryStillKeepsAFactSaidThisSession() {
        com.example.ollamanpc.ai.Conversation conversation = new com.example.ollamanpc.ai.Conversation();
        for (int i = 0; i < 60; i++) {
            conversation.addUser("旧对话" + i);
        }
        DialogueSession session = new DialogueSession();
        session.noteActivity(conversation, 1L);
        conversation.addUser("我等下去下界");
        for (int i = 0; i < 8; i++) {
            conversation.addUser("接着聊" + i);
        }
        List<Episode> facts = FactExtractor.fromSession(
                conversation.turns(), session.startIndex(conversation), 9L, "p");
        assertTrue(facts.stream().anyMatch(episode -> episode.text().contains("下界")));
    }
}
