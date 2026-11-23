package com.example.ollamanpc.world;

/**
 * Tracks whether the bound player has been gone long enough that the first
 * line after they return should still be uneasy. Proximity itself must not
 * clear the absence; only consuming it after a prompt may.
 */
public final class AbsenceClock {

    private long lastSeenGameTime;
    private boolean nearby;
    private boolean pendingUneasy;

    public long lastSeenGameTime() {
        return this.lastSeenGameTime;
    }

    public boolean nearby() {
        return this.nearby;
    }

    public boolean pendingUneasy() {
        return this.pendingUneasy;
    }

    public void load(long lastSeenGameTime, boolean nearby, boolean pendingUneasy) {
        this.lastSeenGameTime = lastSeenGameTime;
        this.nearby = nearby;
        this.pendingUneasy = pendingUneasy;
    }

    /**
     * Update from a tick. When the player just walked back in after a long
     * absence, {@link #pendingUneasy()} becomes true and last-seen stays frozen.
     */
    public void onProximity(long gameTime, boolean isNearby, long uneasyAfterTicks) {
        if (isNearby) {
            if (!this.nearby && leftTooLong(gameTime, uneasyAfterTicks)) {
                this.pendingUneasy = true;
            }
            if (!this.pendingUneasy && gameTime - this.lastSeenGameTime >= 20L) {
                this.lastSeenGameTime = gameTime;
            }
            this.nearby = true;
        } else {
            this.nearby = false;
        }
    }

    public boolean leftTooLong(long gameTime, long uneasyAfterTicks) {
        if (this.pendingUneasy) {
            return true;
        }
        if (this.lastSeenGameTime <= 0L) {
            return false;
        }
        return gameTime - this.lastSeenGameTime > Math.max(1L, uneasyAfterTicks);
    }

    /** Call after the first prompt that used the return mood. */
    public void consumeReturn(long gameTime) {
        this.pendingUneasy = false;
        this.nearby = true;
        this.lastSeenGameTime = gameTime;
    }
}
