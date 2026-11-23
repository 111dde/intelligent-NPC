package com.example.ollamanpc.ai;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class RequestBudgetTest {

    @AfterEach
    void reset() {
        RequestBudget.reset();
    }

    @Test
    void theThirdCallWaitsUntilASlotFrees() {
        RequestBudget.limits(2, 12);
        RequestBudget.Hold first = RequestBudget.tryAcquire(0);
        RequestBudget.Hold second = RequestBudget.tryAcquire(0);
        assertNotNull(first);
        assertNotNull(second);
        assertNull(RequestBudget.tryAcquire(0));
        first.release();
        assertNotNull(RequestBudget.tryAcquire(1));
    }

    @Test
    void thePerMinuteCapSurvivesARelease() {
        RequestBudget.limits(2, 2);
        RequestBudget.Hold first = RequestBudget.tryAcquire(0);
        assertNotNull(RequestBudget.tryAcquire(1));
        first.release();
        assertNull(RequestBudget.tryAcquire(2));
        assertNotNull(RequestBudget.tryAcquire(60_000));
    }
}
