package com.example.nexusmind.world;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AbsenceClockTest {

    private static final long UNEASY_TICKS = 120L * 20L;

    @Test
    void firstMeetingIsNotUneasy() {
        AbsenceClock clock = new AbsenceClock();
        clock.onProximity(1000L, true, UNEASY_TICKS);
        assertFalse(clock.leftTooLong(1000L, UNEASY_TICKS));
        assertEquals(1000L, clock.lastSeenGameTime());
    }

    @Test
    void walkingBackDoesNotClearAbsenceUntilConsumed() {
        AbsenceClock clock = new AbsenceClock();
        clock.onProximity(20L, true, UNEASY_TICKS);
        clock.onProximity(40L, false, UNEASY_TICKS);
        long back = 40L + UNEASY_TICKS + 40L;
        clock.onProximity(back, true, UNEASY_TICKS);

        assertTrue(clock.pendingUneasy());
        assertTrue(clock.leftTooLong(back, UNEASY_TICKS));
        assertEquals(20L, clock.lastSeenGameTime());

        clock.consumeReturn(back);
        assertFalse(clock.pendingUneasy());
        assertFalse(clock.leftTooLong(back + 1L, UNEASY_TICKS));
        assertEquals(back, clock.lastSeenGameTime());
    }

    @Test
    void shortTripIsNotUneasy() {
        AbsenceClock clock = new AbsenceClock();
        clock.onProximity(20L, true, UNEASY_TICKS);
        clock.onProximity(40L, false, UNEASY_TICKS);
        clock.onProximity(80L, true, UNEASY_TICKS);
        assertFalse(clock.pendingUneasy());
        assertFalse(clock.leftTooLong(80L, UNEASY_TICKS));
    }
}
