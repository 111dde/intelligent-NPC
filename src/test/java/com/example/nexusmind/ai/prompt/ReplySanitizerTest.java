package com.example.nexusmind.ai.prompt;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReplySanitizerTest {

    @Test
    void stripsStageDirections() {
        assertEquals("嗯，来了。", ReplySanitizer.sanitize("（轻轻点头）嗯，来了。"));
        assertEquals("别碰。", ReplySanitizer.sanitize("别碰。(turns away)"));
    }

    @Test
    void capsLength() {
        String line = ReplySanitizer.sanitize("一二三四五六七八九十".repeat(10), 8);
        assertEquals(8, line.length());
    }

    @Test
    void prefersSentenceBoundary() {
        String line = ReplySanitizer.sanitize("短句。后面还有很长很长的尾巴不要了。", 6);
        assertEquals("短句。", line);
    }

    @Test
    void eventKindUsesShorterCap() {
        String line = ReplySanitizer.sanitize("一二三四五六七八九十十一十二", 80, ReplySanitizer.Kind.EVENT);
        assertTrue(line.length() <= ReplySanitizer.EVENT_MAX);
    }

    @Test
    void keepsOriginalWhenOnlyStageDirections() {
        String line = ReplySanitizer.sanitize("（微笑）");
        assertTrue(line.contains("微笑"));
    }
}
