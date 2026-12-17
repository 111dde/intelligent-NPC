package com.example.nexusmind.ai.memory;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EpisodeClipTest {

    @Test
    void clipsToFortyCharacters() {
        assertEquals(40, Episode.clip("花".repeat(50)).length());
        assertEquals("给过玫瑰", Episode.clip("  给过玫瑰  "));
    }
}
