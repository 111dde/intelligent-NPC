package com.example.nexusmind.ai.memory;

import com.example.nexusmind.ai.Conversation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DialogueSessionTest {

    @Test
    void farPlayerEndsImmediately() {
        DialogueSession session = openAt(10);
        assertTrue(session.shouldEnd(10L, false, 45 * 20));
    }

    @Test
    void nearbyPlayerWaitsForIdle() {
        DialogueSession session = openAt(100);
        assertFalse(session.shouldEnd(100L + 45 * 20, true, 45 * 20));
        assertTrue(session.shouldEnd(100L + 45 * 20 + 1, true, 45 * 20));
    }

    @Test
    void activityResetsTheIdleClock() {
        Conversation conversation = new Conversation();
        conversation.addUser("已经在聊");
        DialogueSession session = new DialogueSession();
        session.noteActivity(conversation, 100);
        session.noteActivity(new Conversation(), 200);
        assertEquals(1, session.startIndex(conversation));
        assertFalse(session.shouldEnd(200L + 45 * 20, true, 45 * 20));
    }

    private static DialogueSession openAt(long tick) {
        Conversation conversation = new Conversation();
        conversation.addUser("已经在聊");
        DialogueSession session = new DialogueSession();
        session.noteActivity(conversation, tick);
        return session;
    }
}
