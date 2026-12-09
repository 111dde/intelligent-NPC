package com.example.ollamanpc.ai.model;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModelRouterTest {

    private static final String SECRET = "sk-test-secret";

    @Test
    void dialogueUsesOllamaAndDoesNotFallBack() {
        ProviderSettings settings = settings(ProviderSettings.OLLAMA, true, "cloud");
        Route route = ModelRouter.choose(Purpose.DIALOGUE, settings, Map.of("OLLAMA_NPC_API_KEY", SECRET)::get);
        assertTrue(route.ok());
        assertEquals(ProviderSettings.OLLAMA, route.providerId());
        assertEquals("qwen", route.model());
        assertFalse(route.logLine(Purpose.DIALOGUE, 12L).contains("fallbackUsed=true"));
        assertTrue(route.logLine(Purpose.DIALOGUE, 12L).contains("fallbackUsed=false"));
    }

    @Test
    void cloudRouteKeepsTheKeyOutOfTheLog() {
        ProviderSettings settings = settings(ProviderSettings.OPENAI, true, "cloud");
        Function<String, String> keys = name -> SECRET;
        Route route = ModelRouter.choose(Purpose.DIALOGUE, settings, keys);
        assertTrue(route.ok());
        assertEquals(SECRET, route.apiKey());
        assertFalse(route.logLine(Purpose.DIALOGUE, 30L).contains(SECRET));
        assertTrue(route.logLine(Purpose.DIALOGUE, 30L).contains("provider=openai_compatible"));
    }

    @Test
    void blankKeyStillRoutesOpenAiCompatible() {
        ProviderSettings settings = settings(ProviderSettings.OPENAI, true, "cloud");
        Route route = ModelRouter.choose(Purpose.DIALOGUE, settings, name -> null);
        assertTrue(route.ok());
        assertEquals("", route.apiKey());
        assertEquals(ProviderSettings.OPENAI, route.providerId());
    }

    @Test
    void blankBaseUrlIsNotSelected() {
        ProviderSettings settings = new ProviderSettings(
                ProviderSettings.OPENAI, ProviderSettings.OLLAMA, "canned",
                "http://127.0.0.1:11434", "qwen",
                "", "cloud-model",
                true, "OLLAMA_NPC_API_KEY", 20, 120);
        Route route = ModelRouter.choose(Purpose.DIALOGUE, settings, name -> SECRET);
        assertEquals(ErrorKind.CLOUD_DISABLED, route.error());
    }

    @Test
    void summarizeCanUseTheCloudWhileDialogueStaysLocal() {
        ProviderSettings settings = new ProviderSettings(
                ProviderSettings.OLLAMA, ProviderSettings.OPENAI, "none",
                "http://127.0.0.1:11434", "qwen",
                "https://api.example.com/v1", "cloud-model",
                true, "OLLAMA_NPC_API_KEY", 20, 120);
        Route dialogue = ModelRouter.choose(Purpose.DIALOGUE, settings, name -> SECRET);
        Route summary = ModelRouter.choose(Purpose.SUMMARIZE, settings, name -> SECRET);
        assertEquals(ProviderSettings.OLLAMA, dialogue.providerId());
        assertEquals("qwen", dialogue.model());
        assertEquals(ProviderSettings.OPENAI, summary.providerId());
        assertEquals("cloud-model", summary.model());
        assertFalse(summary.logLine(Purpose.SUMMARIZE, 8L).contains(SECRET));
    }

    @Test
    void legacyOllamaBlockStillAppliesWhileCommonFileIsDefault() {
        ProviderSettings merged = ModelSettings.merge(
                "http://10.0.0.2:11434", "custom:latest", 45, installed(
                        ProviderSettings.DEFAULT_OLLAMA_URL, ProviderSettings.DEFAULT_OLLAMA_MODEL, 30));
        assertEquals("http://10.0.0.2:11434", merged.ollamaBaseUrl());
        assertEquals("custom:latest", merged.ollamaModel());
        assertEquals(45, merged.timeoutSeconds());
    }

    @Test
    void editedCommonFileWinsOverLegacy() {
        ProviderSettings merged = ModelSettings.merge(
                "http://10.0.0.2:11434", "custom:latest", 45,
                installed("http://127.0.0.1:11435", "new:latest", 90));
        assertEquals("http://127.0.0.1:11435", merged.ollamaBaseUrl());
        assertEquals("new:latest", merged.ollamaModel());
        assertEquals(90, merged.timeoutSeconds());
    }

    @Test
    void oldDefaultTimeoutDoesNotOverrideTheShorterDialogueTimeout() {
        ProviderSettings merged = ModelSettings.merge(
                ProviderSettings.DEFAULT_OLLAMA_URL, ProviderSettings.DEFAULT_OLLAMA_MODEL, 120,
                installed(ProviderSettings.DEFAULT_OLLAMA_URL, ProviderSettings.DEFAULT_OLLAMA_MODEL, 30));
        assertEquals(30, merged.timeoutSeconds());
    }

    private static ModelSettings.InstalledModel installed(String url, String model, int timeout) {
        return new ModelSettings.InstalledModel(
                ProviderSettings.OLLAMA, ProviderSettings.OLLAMA, "none",
                url, model, false, "https://api.example.com/v1", "your-cloud-model",
                ProviderSettings.DEFAULT_KEY_ENV, timeout, 120);
    }

    private static ProviderSettings settings(String dialogue, boolean cloudEnabled, String fallback) {
        return new ProviderSettings(
                dialogue, ProviderSettings.OLLAMA, fallback,
                "http://127.0.0.1:11434", "qwen",
                "https://api.example.com/v1", "cloud-model",
                cloudEnabled, "OLLAMA_NPC_API_KEY", 20, 120);
    }
}
