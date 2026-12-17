package com.example.nexusmind.ai.memory;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImportantMemoryTest {

    @Test
    void giftIsVisibleAndModelGuessIsNot() {
        RelationFact gift = RelationFact.confirmed(1L, RelationFact.SOURCE_GIFT, "给过花", "player");
        RelationFact guess = new RelationFact("id", 2L, RelationFact.SOURCE_MODEL, 1.0F, "玩家喜欢挖矿", "player");
        Episode touch = new Episode("t", 3L, "touch", 0.35F, "室外摸头", "player");

        List<String> lines = ImportantMemory.lines(
                List.of("出生点在主世界"),
                List.of(gift, guess),
                List.of(touch, new Episode("g", 4L, "gift", 0.7F, "给过花", "player")));

        assertEquals(List.of("出生点在主世界", "给过花"), lines);
        assertFalse(RelationLedger.accept(guess));
        assertNull(RelationFact.confirmed(1L, RelationFact.SOURCE_MODEL, "编的", "player"));
    }

    @Test
    void placesRecordBirthOnceAndANewDimensionOnce() {
        PlaceLog log = new PlaceLog();
        assertTrue(log.noteBirth("minecraft:overworld", 4, 64, 4));
        assertFalse(log.noteBirth("minecraft:overworld", 9, 64, 9));
        assertFalse(log.noteVisit("minecraft:overworld", 20, 70, 20));
        assertTrue(log.noteVisit("minecraft:the_nether", 8, 64, 8));
        assertFalse(log.noteVisit("minecraft:the_nether", 12, 40, 12));

        assertEquals(List.of("出生点在主世界", "一起去过下界"), log.labels());
        assertEquals(PlaceLog.VisitKind.AGAIN, log.observeVisit("minecraft:the_nether", 1, 1, 1));
        assertEquals(PlaceLog.VisitKind.FIRST, log.observeVisit("minecraft:the_end", 1, 1, 1));
    }
}
