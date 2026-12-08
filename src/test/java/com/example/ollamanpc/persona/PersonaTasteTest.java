package com.example.ollamanpc.persona;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PersonaTasteTest {

    @Test
    void frasnowAndYukinoDisagreeOnCakeAndPoppy() {
        Persona frasnow = PersonaRegistry.get("frasnow");
        Persona yukino = PersonaRegistry.get("yukino");

        assertEquals(PersonaTaste.Kind.DISLIKED,
                PersonaTaste.of(frasnow, "minecraft:cake", false, false));
        assertEquals(PersonaTaste.Kind.LIKED,
                PersonaTaste.of(yukino, "minecraft:cake", false, false));

        assertEquals(PersonaTaste.Kind.LIKED,
                PersonaTaste.of(frasnow, "minecraft:poppy", true, false));
        assertEquals(PersonaTaste.Kind.NEUTRAL,
                PersonaTaste.of(yukino, "minecraft:poppy", true, false));

        assertEquals(PersonaTaste.Kind.DISLIKED,
                PersonaTaste.of(yukino, "minecraft:diamond", false, false));
        assertEquals(PersonaTaste.Kind.NEUTRAL,
                PersonaTaste.of(frasnow, "minecraft:diamond", false, false));
    }

    @Test
    void touchLinesAndScalesDiffer() {
        assertNotEquals(
                PersonaReactions.touchEvent("frasnow", "pat_head"),
                PersonaReactions.touchEvent("yukino", "pat_head"));
        assertTrue(PersonaReactions.touchScale("yukino", "hold_hand")
                > PersonaReactions.touchScale("frasnow", "hold_hand"));
        assertTrue(PersonaReactions.giftEvent("yukino", "蛋糕", false).contains("高兴"));
        assertTrue(PersonaReactions.giftEvent("frasnow", "花", false).contains("嘴上不说好"));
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
        Persona original = PersonaRegistry.get("frasnow");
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
