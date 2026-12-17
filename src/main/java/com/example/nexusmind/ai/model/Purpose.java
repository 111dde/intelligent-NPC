package com.example.nexusmind.ai.model;

public enum Purpose {
    DIALOGUE("dialogue"),
    SUMMARIZE("summarize"),
    ACT_SELECT("act-select");

    private final String id;

    Purpose(String id) {
        this.id = id;
    }

    public String id() {
        return this.id;
    }
}
