package com.example.nexusmind.ai.prompt;

/** Short-lived emotional overlay. Rules set it; the model never writes the value. */
public enum Mood {
    CALM("calm"),
    COLD("cold"),
    ATTACHED("attached"),
    UNEASY("uneasy"),
    COMBAT_ALERT("combat-alert");

    private final String id;

    Mood(String id) {
        this.id = id;
    }

    public String id() {
        return this.id;
    }

    public static Mood fromId(String id) {
        if (id == null || id.isBlank()) {
            return CALM;
        }
        for (Mood mood : values()) {
            if (mood.id.equals(id)) {
                return mood;
            }
        }
        return CALM;
    }
}
