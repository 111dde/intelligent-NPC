package com.example.ollamanpc.persona;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PersonaParserTest {

    @Test
    void readsReservedFields() {
        Persona persona = PersonaParser.parse("""
                {
                  "id": "custom",
                  "displayName": "测试",
                  "prompt": "你是测试角色。",
                  "maxChars": 20,
                  "voiceId": "voice-a",
                  "canned": [{"mood": "uneasy", "line": "你还知道回来。"}],
                  "likedItems": ["minecraft:poppy"],
                  "dislikedItems": ["minecraft:wither_rose"]
                }
                """);
        assertEquals("custom", persona.id());
        assertEquals(20, persona.maxChars());
        assertEquals("voice-a", persona.voiceId());
        assertEquals(1, persona.canned().size());
        assertEquals("uneasy", persona.canned().get(0).mood());
        assertTrue(persona.likedItems().contains("minecraft:poppy"));
        assertTrue(persona.dislikedItems().contains("minecraft:wither_rose"));
    }

    @Test
    void missingOptionalFieldsDefault() {
        Persona persona = PersonaParser.parse("{\"id\":\"x\",\"prompt\":\"hi\"}");
        assertEquals("x", persona.displayName());
        assertEquals(0, persona.maxChars());
        assertTrue(persona.canned().isEmpty());
        assertTrue(persona.likedItems().isEmpty());
    }

    @Test
    void roundTripPreservesFields() {
        Persona original = PersonaParser.parse("""
                {
                  "id": "custom",
                  "displayName": "测试",
                  "prompt": "你是测试角色。",
                  "maxChars": 20,
                  "voiceId": "voice-a",
                  "canned": [{"mood": "uneasy", "line": "你还知道回来。"}],
                  "likedItems": ["minecraft:poppy"],
                  "dislikedItems": ["minecraft:wither_rose"]
                }
                """);
        Persona again = PersonaParser.parse(PersonaParser.toJson(original));
        assertEquals(original, again);
    }
}
