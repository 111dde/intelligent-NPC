package com.example.ollamanpc.config;

import com.example.ollamanpc.ai.model.ProviderSettings;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerModelOverlayTest {

    @Test
    void prefsOverrideUrlAndForceOpenAiCompatible() {
        ProviderSettings base = new ProviderSettings(
                ProviderSettings.OLLAMA, ProviderSettings.OLLAMA, "canned",
                "http://127.0.0.1:11434", "qwen",
                "https://api.example.com/v1", "cloud-model",
                true, "OLLAMA_NPC_API_KEY", 30, 120);
        PlayerModelPrefs prefs = prefs("http://127.0.0.1:11434/v1", "mine:latest", "sk-test", true);
        ProviderSettings out = PlayerModelOverlay.apply(base, prefs);
        assertEquals(ProviderSettings.OPENAI, out.dialogueProvider());
        assertEquals("http://127.0.0.1:11434/v1", out.cloudBaseUrl());
        assertEquals("mine:latest", out.cloudModel());
    }

    @Test
    void prefsKeyBeatsEnv() {
        ProviderSettings settings = new ProviderSettings(
                ProviderSettings.OPENAI, ProviderSettings.OPENAI, "canned",
                "http://127.0.0.1:11434", "qwen",
                "http://127.0.0.1:11434/v1", "qwen",
                true, "OLLAMA_NPC_API_KEY", 30, 120);
        PlayerModelPrefs prefs = prefs("http://127.0.0.1:11434/v1", "qwen", "from-ui", true);
        String key = PlayerModelOverlay.resolveApiKey(prefs, settings,
                Map.of("OLLAMA_NPC_API_KEY", "from-env")::get);
        assertEquals("from-ui", key);
    }

    @Test
    void emptyPrefsFallsBackToEnv() {
        ProviderSettings settings = new ProviderSettings(
                ProviderSettings.OPENAI, ProviderSettings.OPENAI, "canned",
                "http://127.0.0.1:11434", "qwen",
                "http://127.0.0.1:11434/v1", "qwen",
                true, "OLLAMA_NPC_API_KEY", 30, 120);
        String key = PlayerModelOverlay.resolveApiKey(PlayerModelPrefs.empty(), settings,
                Map.of("OLLAMA_NPC_API_KEY", "from-env")::get);
        assertEquals("from-env", key);
    }

    @Test
    void jsonRoundTripKeepsVoiceFlags() {
        PlayerModelPrefs prefs = new PlayerModelPrefs(
                "http://x/v1", "m", "sk-secret-value",
                "http://tts", "tk", "http://asr", "ak", false,
                true, true, false, "tts-1", "whisper-1", 10);
        PlayerModelPrefs again = PlayerModelPrefs.fromJson(prefs.toJson());
        assertEquals(prefs, again);
        assertTrue(again.ttsEnabled());
        assertTrue(again.asrEnabled());
        assertFalse(again.systemTtsFallback());
        assertEquals(10, again.asrMaxSeconds());
        assertTrue(again.toSafeLogLine().contains("llmKey=set"));
        assertTrue(!again.toSafeLogLine().contains("sk-secret-value"));
    }

    @Test
    void sharedVoiceKeyUsesLlm() {
        PlayerModelPrefs prefs = prefs("http://x/v1", "m", "shared", true);
        assertEquals("shared", prefs.resolvedTtsApiKey());
        assertEquals("shared", prefs.resolvedAsrApiKey());
        assertEquals("http://x/v1", prefs.resolvedTtsBaseUrl());
    }

    @Test
    void voiceDefaultsOff() {
        assertFalse(PlayerModelPrefs.empty().ttsEnabled());
        assertFalse(PlayerModelPrefs.empty().asrEnabled());
    }

    private static PlayerModelPrefs prefs(String url, String model, String key, boolean share) {
        return new PlayerModelPrefs(url, model, key, "", "", "", "", share,
                false, false, true, "tts-1", "whisper-1", 8);
    }
}
