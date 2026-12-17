package com.example.nexusmind.ai;

import com.example.nexusmind.persona.Persona;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class CannedLinesTest {

    @Test
    void moodPicksTheMatchingBuiltinLine() {
        assertEquals("……别凑过来。", CannedLines.pick(List.of(), "aevira", "cold", 0));
        assertEquals("……别凑过来。", CannedLines.pick(List.of(), "frasnow", "cold", 0));
        assertEquals("你去了好久，我好怕。", CannedLines.pick(List.of(), "yukino", "uneasy", 0));
    }

    @Test
    void customLinesReplaceTheBuiltinSet() {
        List<Persona.CannedLine> custom = List.of(new Persona.CannedLine("calm", "自定义。"));
        assertEquals("自定义。", CannedLines.pick(custom, "aevira", "calm", 3));
    }

    @Test
    void anEmptyPoolBecomesThePlaceholder() {
        List<Persona.CannedLine> blank = List.of(new Persona.CannedLine("calm", "  "));
        assertEquals(CannedLines.PLACEHOLDER, CannedLines.pick(blank, "aevira", "calm", 0));
        assertFalse(CannedLines.pick(List.of(), "aevira", "cold", 0).isBlank());
    }
}
