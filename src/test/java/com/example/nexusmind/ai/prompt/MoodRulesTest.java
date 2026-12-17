package com.example.nexusmind.ai.prompt;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MoodRulesTest {

    @Test
    void combatWinsOverEverything() {
        assertEquals(Mood.COMBAT_ALERT,
                MoodRules.resolve(90.0F, true, true, true));
    }

    @Test
    void coldThenUneasyThenAttached() {
        assertEquals(Mood.COLD, MoodRules.resolve(90.0F, false, true, true));
        assertEquals(Mood.UNEASY, MoodRules.resolve(90.0F, false, true, false));
        assertEquals(Mood.ATTACHED, MoodRules.resolve(90.0F, false, false, false));
        assertEquals(Mood.CALM, MoodRules.resolve(40.0F, false, false, false));
    }
}
