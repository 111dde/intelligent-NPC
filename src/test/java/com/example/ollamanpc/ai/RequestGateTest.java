package com.example.ollamanpc.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RequestGateTest {

    @Test
    void cancelInvalidatesTheToken() {
        RequestGate gate = new RequestGate();
        int token = gate.open(0, 30);
        assertTrue(gate.isCurrent(token));
        assertTrue(gate.cancel());
        assertFalse(gate.isCurrent(token));
        assertFalse(gate.cancel());
    }

    @Test
    void watchdogWaitsUntilTheTimeoutPlusFiveSeconds() {
        RequestGate gate = new RequestGate();
        gate.open(0, 30);
        long limit = 30L * 20L + RequestGate.WATCHDOG_EXTRA_TICKS;
        assertFalse(gate.expired(limit));
        assertTrue(gate.expired(limit + 1));
    }
}
