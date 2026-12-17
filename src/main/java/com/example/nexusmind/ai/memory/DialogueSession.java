package com.example.nexusmind.ai.memory;

import com.example.nexusmind.ai.Conversation;

/** In-memory only. A session is "talking right now", not a saved NBT object. */
public final class DialogueSession {

    private boolean active;
    private long lastActivityTick;
    /** Absolute cursor: {@code discarded + size} at the moment the session opened. */
    private int startAbsolute;

    public boolean active() {
        return this.active;
    }

    /**
     * Index of the first turn that belongs to this session. Shrinks when the
     * conversation drops older turns from the front, so a fact said after the
     * cap was already full is still inside the window.
     */
    public int startIndex(Conversation conversation) {
        int index = this.startAbsolute - conversation.discarded();
        if (index < 0) {
            return 0;
        }
        return Math.min(index, conversation.size());
    }

    public long lastActivityTick() {
        return this.lastActivityTick;
    }

    public void noteActivity(Conversation conversation, long tick) {
        if (!this.active) {
            this.active = true;
            this.startAbsolute = conversation.discarded() + conversation.size();
        }
        this.lastActivityTick = tick;
    }

    public boolean shouldEnd(long tick, boolean playerClose, int idleTicks) {
        if (!this.active) {
            return false;
        }
        if (!playerClose) {
            return true;
        }
        return idleTicks > 0 && tick - this.lastActivityTick > idleTicks;
    }

    public void close() {
        this.active = false;
    }
}
