package com.example.nexusmind.security;

/**
 * Pure rules for who may open the dialogue panel and see private history.
 * Spectators may see in-world bubbles; they do not receive conversation JSON.
 */
public final class DialoguePanelAccess {

    /** Matches an empty {@code Conversation.toJson} array. */
    public static final String EMPTY_HISTORY_JSON = "[]";

    public static boolean mayOpenPrivatePanel(boolean mayWrite) {
        return mayWrite;
    }

    public static String historyJsonForViewer(boolean mayWrite, String fullHistoryJson) {
        if (!mayWrite) {
            return EMPTY_HISTORY_JSON;
        }
        return fullHistoryJson == null || fullHistoryJson.isBlank()
                ? EMPTY_HISTORY_JSON
                : fullHistoryJson;
    }

    private DialoguePanelAccess() {
    }
}
