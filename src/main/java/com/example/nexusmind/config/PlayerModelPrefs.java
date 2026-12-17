package com.example.nexusmind.config;

import com.example.nexusmind.ai.model.ProviderSettings;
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
        boolean voiceShareLlmKey,
        boolean ttsEnabled,
        boolean asrEnabled,
        boolean systemTtsFallback,
        String ttsModel,
        String asrModel,
        int asrMaxSeconds
) {
    public PlayerModelPrefs {
        llmBaseUrl = nullToEmpty(llmBaseUrl);
        llmModel = nullToEmpty(llmModel);
        llmApiKey = nullToEmpty(llmApiKey);
        ttsBaseUrl = nullToEmpty(ttsBaseUrl);
        ttsApiKey = nullToEmpty(ttsApiKey);
        asrBaseUrl = nullToEmpty(asrBaseUrl);
        asrApiKey = nullToEmpty(asrApiKey);
        ttsModel = nullToEmpty(ttsModel);
        asrModel = nullToEmpty(asrModel);
        if (ttsModel.isBlank()) {
            ttsModel = "tts-1";
        }
        if (asrModel.isBlank()) {
            asrModel = "whisper-1";
        }
        if (asrMaxSeconds <= 0) {
            asrMaxSeconds = 8;
        }
        asrMaxSeconds = Math.clamp(asrMaxSeconds, 2, 20);
    }

    public static PlayerModelPrefs empty() {
        return new PlayerModelPrefs("", "", "", "", "", "", "", true, false, false, true, "tts-1", "whisper-1", 8);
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
                true,
                false,
                false,
                true,
                "tts-1",
                "whisper-1",
                8);
    }

    public boolean hasLlmOverride() {
        return !llmBaseUrl.isBlank() || !llmModel.isBlank() || !llmApiKey.isBlank();
    }

    public boolean hasTtsEndpoint() {
        return !ttsBaseUrl.isBlank() || (voiceShareLlmKey && !llmBaseUrl.isBlank());
    }

    public boolean hasAsrEndpoint() {
        return !asrBaseUrl.isBlank() || (voiceShareLlmKey && !llmBaseUrl.isBlank());
    }

    public int asrMaxMs() {
        return asrMaxSeconds * 1000;
    }

    /** Prefer dedicated TTS URL; else reuse LLM URL when sharing is on. */
    public String resolvedTtsBaseUrl() {
        if (!ttsBaseUrl.isBlank()) {
            return ttsBaseUrl;
        }
        if (voiceShareLlmKey) {
            return llmBaseUrl;
        }
        return "";
    }

    public String resolvedAsrBaseUrl() {
        if (!asrBaseUrl.isBlank()) {
            return asrBaseUrl;
        }
        if (voiceShareLlmKey) {
            return llmBaseUrl;
        }
        return "";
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
                share,
                bool(voice, "ttsEnabled", false),
                bool(voice, "asrEnabled", false),
                bool(voice, "systemTtsFallback", true),
                text(voice, "ttsModel"),
                text(voice, "asrModel"),
                intVal(voice, "asrMaxSeconds", 8));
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
        voice.addProperty("ttsEnabled", ttsEnabled);
        voice.addProperty("asrEnabled", asrEnabled);
        voice.addProperty("systemTtsFallback", systemTtsFallback);
        voice.addProperty("ttsModel", ttsModel);
        voice.addProperty("asrModel", asrModel);
        voice.addProperty("asrMaxSeconds", asrMaxSeconds);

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
                + " ttsKey=" + (ttsApiKey.isBlank() ? "empty" : "set")
                + " asrUrl=" + asrBaseUrl
                + " asrKey=" + (asrApiKey.isBlank() ? "empty" : "set")
                + " shareKey=" + voiceShareLlmKey
                + " tts=" + ttsEnabled
                + " asr=" + asrEnabled
                + " sysTts=" + systemTtsFallback
                + " asrMax=" + asrMaxSeconds;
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

    private static boolean bool(JsonObject obj, String key, boolean fallback) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return fallback;
        }
        return obj.get(key).getAsBoolean();
    }

    private static int intVal(JsonObject obj, String key, int fallback) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return fallback;
        }
        try {
            return obj.get(key).getAsInt();
        } catch (Exception e) {
            return fallback;
        }
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value.trim();
    }
}
