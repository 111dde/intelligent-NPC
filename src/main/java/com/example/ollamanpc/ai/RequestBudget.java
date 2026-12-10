package com.example.ollamanpc.ai;

import java.util.ArrayDeque;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Server-authoritative caps on model HTTP calls (in-flight + per minute).
 * Dialogue requests are issued by the server process; the client may show UX
 * cool-downs but does not own this budget. Key material stays out of world saves.
 */
public final class RequestBudget {

    public static final int DEFAULT_IN_FLIGHT = 2;
    public static final int DEFAULT_PER_MINUTE = 12;

    private static int maxInFlight = DEFAULT_IN_FLIGHT;
    private static int maxPerMinute = DEFAULT_PER_MINUTE;
    private static int inFlight;
    private static final ArrayDeque<Long> CALLS = new ArrayDeque<>();

    public static synchronized boolean hasRoom(long nowMs) {
        prune(nowMs);
        return inFlight < maxInFlight && CALLS.size() < maxPerMinute;
    }

    public static synchronized Hold tryAcquire(long nowMs) {
        prune(nowMs);
        if (inFlight >= maxInFlight || CALLS.size() >= maxPerMinute) {
            return null;
        }
        inFlight++;
        CALLS.addLast(nowMs);
        return new Hold();
    }

    public static synchronized void finish() {
        if (inFlight > 0) {
            inFlight--;
        }
    }

    public static synchronized void limits(int inFlightCap, int perMinute) {
        maxInFlight = Math.max(1, inFlightCap);
        maxPerMinute = Math.max(1, perMinute);
    }

    public static synchronized void reset() {
        inFlight = 0;
        CALLS.clear();
        maxInFlight = DEFAULT_IN_FLIGHT;
        maxPerMinute = DEFAULT_PER_MINUTE;
    }

    private static void prune(long nowMs) {
        while (!CALLS.isEmpty() && nowMs - CALLS.peekFirst() >= 60_000L) {
            CALLS.removeFirst();
        }
    }

    public static final class Hold {
        private final AtomicBoolean open = new AtomicBoolean(true);

        public void release() {
            if (open.compareAndSet(true, false)) {
                RequestBudget.finish();
            }
        }

        private Hold() {
        }
    }

    private RequestBudget() {
    }
}
