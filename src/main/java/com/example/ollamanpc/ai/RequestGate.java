package com.example.ollamanpc.ai;

/**
 * One in-flight dialogue per NPC. A late callback whose token no longer matches
 * must not write. The watchdog is the reply timeout plus five seconds.
 */
public final class RequestGate {

    public static final long WATCHDOG_EXTRA_TICKS = 20L * 5L;

    private volatile int generation;
    private volatile boolean open;
    private volatile long startedTick;
    private volatile long limitTicks;

    public int open(long gameTime, int timeoutSeconds) {
        this.startedTick = gameTime;
        this.limitTicks = Math.max(1, timeoutSeconds) * 20L + WATCHDOG_EXTRA_TICKS;
        this.open = true;
        return ++this.generation;
    }

    public void extend(int timeoutSeconds) {
        if (!this.open) {
            return;
        }
        long limit = Math.max(1, timeoutSeconds) * 20L + WATCHDOG_EXTRA_TICKS;
        if (limit > this.limitTicks) {
            this.limitTicks = limit;
        }
    }

    public boolean isOpen() {
        return this.open;
    }

    public boolean isCurrent(int token) {
        return this.open && token == this.generation;
    }

    public void close() {
        this.open = false;
    }

    /** Drops the in-flight token. Returns whether a request was still open. */
    public boolean cancel() {
        boolean wasOpen = this.open;
        this.open = false;
        this.generation++;
        return wasOpen;
    }

    public boolean expired(long now) {
        return this.open && now - this.startedTick > this.limitTicks;
    }
}
