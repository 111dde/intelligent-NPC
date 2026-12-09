package com.example.ollamanpc.config;

import com.example.ollamanpc.ai.model.ProviderSettings;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Installation-local model prefs edited by the in-game screen.
 * Not part of a world save. Keys stay on this machine's config folder.
 */
public record PlayerModelPrefs(
        String llmBaseUrl,
        String llmModel,
        String llmApiKey,
        String ttsBaseUrl,
        String ttsApiKey,
        String asrBaseUrl,
        String asrApiKey,
        boolean voiceShareLlmKey
) {
    public PlayerModelPrefs {
        llmBaseUrl = nullToEmpty(llmBaseUrl);
        llmModel = nullToEmpty(llmModel);
        llmApiKey = nullToEmpty(llmApiKey);
        ttsBaseUrl = nullToEmpty(ttsBaseUrl);
        ttsApiKey = nullToEmpty(ttsApiKey);
        asrBaseUrl = nullToEmpty(asrBaseUrl);
        asrApiKey = nullToEmpty(asrApiKey);
    }

    public static PlayerModelPrefs empty() {
        return new PlayerModelPrefs("", "", "", "", "", "", "", true);
    }

    public static PlayerModelPrefs defaultsForUi() {
        return new PlayerModelPrefs(
                "http://127.0.0.1:11434/v1",
                ProviderSettings.DEFAULT_OLLAMA_MODEL,
                "",
                "",
                "",
                "",
                "",
                true);
    }

    public boolean hasLlmOverride() {
        return !llmBaseUrl.isBlank() || !llmModel.isBlank() || !llmApiKey.isBlank();
    }

    public String resolvedTtsApiKey() {
        if (voiceShareLlmKey) {
            return llmApiKey;
        }
        return ttsApiKey;
    }

    public String resolvedAsrApiKey() {
        if (voiceShareLlmKey) {
            return llmApiKey;
        }
        return asrApiKey;
    }

    public static PlayerModelPrefs fromJson(String json) {
        if (json == null || json.isBlank()) {
            return empty();
        }
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        JsonObject llm = object(root, "llm");
        JsonObject voice = object(root, "voice");
        boolean share = !voice.has("shareLlmApiKey") || voice.get("shareLlmApiKey").getAsBoolean();
        return new PlayerModelPrefs(
                text(llm, "baseUrl"),
                text(llm, "model"),
                text(llm, "apiKey"),
                text(voice, "ttsBaseUrl"),
                text(voice, "ttsApiKey"),
                text(voice, "asrBaseUrl"),
                text(voice, "asrApiKey"),
                share);
    }

    public String toJson() {
        JsonObject llm = new JsonObject();
        llm.addProperty("baseUrl", llmBaseUrl);
        llm.addProperty("model", llmModel);
        llm.addProperty("apiKey", llmApiKey);

        JsonObject voice = new JsonObject();
        voice.addProperty("ttsBaseUrl", ttsBaseUrl);
        voice.addProperty("ttsApiKey", ttsApiKey);
        voice.addProperty("asrBaseUrl", asrBaseUrl);
        voice.addProperty("asrApiKey", asrApiKey);
        voice.addProperty("shareLlmApiKey", voiceShareLlmKey);

        JsonObject root = new JsonObject();
        root.add("llm", llm);
        root.add("voice", voice);
        return root.toString();
    }

    /** Never write the raw key into logs. */
    public String toSafeLogLine() {
        return "llmUrl=" + llmBaseUrl
                + " llmModel=" + llmModel
                + " llmKey=" + (llmApiKey.isBlank() ? "empty" : "set")
                + " ttsUrl=" + ttsBaseUrl
                + " asrUrl=" + asrBaseUrl
                + " shareKey=" + voiceShareLlmKey;
    }

    private static JsonObject object(JsonObject root, String key) {
        if (root.has(key) && root.get(key).isJsonObject()) {
            return root.getAsJsonObject(key);
        }
        return new JsonObject();
    }

    private static String text(JsonObject obj, String key) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return "";
        }
        return obj.get(key).getAsString();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value.trim();
    }
}
