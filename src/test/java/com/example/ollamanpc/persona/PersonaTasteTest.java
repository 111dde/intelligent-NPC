package com.example.ollamanpc.persona;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PersonaTasteTest {

    @Test
    void aeviraAndYukinoDisagreeOnCakeAndPoppy() {
        Persona aevira = PersonaRegistry.get("aevira");
        Persona yukino = PersonaRegistry.get("yukino");

        assertEquals("艾薇拉", aevira.displayName());
        assertEquals(PersonaRegistry.DEFAULT_ID, PersonaRegistry.canonicalize("frasnow"));
        assertEquals(aevira, PersonaRegistry.get("frasnow"));

        assertEquals(PersonaTaste.Kind.DISLIKED,
                PersonaTaste.of(aevira, "minecraft:cake", false, false));
        assertEquals(PersonaTaste.Kind.LIKED,
                PersonaTaste.of(yukino, "minecraft:cake", false, false));

        assertEquals(PersonaTaste.Kind.LIKED,
                PersonaTaste.of(aevira, "minecraft:poppy", true, false));
        assertEquals(PersonaTaste.Kind.NEUTRAL,
                PersonaTaste.of(yukino, "minecraft:poppy", true, false));

        assertEquals(PersonaTaste.Kind.DISLIKED,
                PersonaTaste.of(yukino, "minecraft:diamond", false, false));
        assertEquals(PersonaTaste.Kind.NEUTRAL,
                PersonaTaste.of(aevira, "minecraft:diamond", false, false));
    }

    @Test
    void touchLinesAndScalesDiffer() {
        assertNotEquals(
                PersonaReactions.touchEvent("aevira", "pat_head"),
                PersonaReactions.touchEvent("yukino", "pat_head"));
        assertTrue(PersonaReactions.touchScale("yukino", "hold_hand")
                > PersonaReactions.touchScale("aevira", "hold_hand"));
        assertTrue(PersonaReactions.giftEvent("yukino", "蛋糕", false).contains("高兴"));
        assertTrue(PersonaReactions.giftEvent("aevira", "花", false).contains("嘴上不说好"));
    }

    @Test
    void emptyListsStillAllowFlowerAndDecayFallback() {
        Persona empty = new Persona("x", "x", "prompt");
        assertEquals(PersonaTaste.Kind.LIKED,
                PersonaTaste.of(empty, "minecraft:poppy", true, false));
        assertEquals(PersonaTaste.Kind.DISLIKED,
                PersonaTaste.of(empty, "minecraft:wither_rose", false, true));
    }

    @Test
    void modelCannotInventLikedItemsOnPersonaRecord() {
        Persona original = PersonaRegistry.get("aevira");
        List<String> liked = original.likedItems();
        assertFalse(liked.isEmpty());
        try {
            liked.add("minecraft:dirt");
            throw new AssertionError("likedItems must be unmodifiable");
        } catch (UnsupportedOperationException expected) {
            // Persona fields are fixed after construction.
        }
        assertFalse(original.likedItems().contains("minecraft:dirt"));
    }
}
