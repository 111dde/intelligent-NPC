package com.example.nexusmind.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConversationTest {

    @Test
    void rollbackDropsUnansweredUserOnly() {
        Conversation conversation = new Conversation();
        conversation.addUser("第一句");
        conversation.addAssistant("嗯。");
        conversation.addUser("失败这句");
        assertTrue(conversation.rollbackUnansweredUser());
        assertEquals(2, conversation.size());
        assertEquals("嗯。", conversation.turns().get(1).content());
        assertFalse(conversation.rollbackUnansweredUser());
    }

    @Test
    void eventTurnsAreMarkedInWindow() {
        Conversation conversation = new Conversation();
        conversation.addEvent("（玩家把玫瑰送给了你）");
        ChatTurn turn = conversation.recentRounds(6).get(0);
        assertTrue(turn.content().startsWith("[事件]"));
        assertTrue(turn.event());
    }
}
