package com.example.nexusmind.ai.prompt;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReplyCheckTest {

    @Test
    void spokenLinesStay() {
        assertTrue(ReplyCheck.speech("嗯，来了。"));
        assertTrue(ReplyCheck.speech("……谁碰的。"));
    }

    @Test
    void stageDirectionsAreRejected() {
        assertFalse(ReplyCheck.speech("（微笑）"));
        assertFalse(ReplyCheck.speech("*轻轻点头*"));
        assertFalse(ReplyCheck.speech("【看向别处】"));
        assertFalse(ReplyCheck.speech("   "));
    }
}
