package com.example.ollamanpc.config;

import com.example.ollamanpc.ai.model.ProviderSettings;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ModelConfigResolveTest {

    @Test
    void defaultsPreferOpenAiCompatibleLocalV1() {
        ModelConfig.Snapshot snap = ModelEndpointResolve.defaults();
        assertEquals(ProviderSettings.OPENAI, snap.dialogue());
        assertEquals("http://127.0.0.1:11434/v1", snap.cloudBaseUrl());
        assertEquals(ProviderSettings.DEFAULT_OLLAMA_MODEL, snap.cloudModel());
    }

    @Test
    void legacyOllamaCustomUrlMapsWhenPrimaryIsUntouched() {
        ModelConfig.Snapshot snap = ModelEndpointResolve.resolve(
                ProviderSettings.OPENAI,
                "http://127.0.0.1:11434/v1",
                ProviderSettings.DEFAULT_OLLAMA_MODEL,
                ProviderSettings.DEFAULT_KEY_ENV,
                "canned",
                "",
                30,
                120,
                "",
                "",
                "http://10.0.0.5:11434",
                "mine:latest",
                true,
                "https://api.example.com/v1",
                "your-cloud-model",
                ProviderSettings.DEFAULT_KEY_ENV);
        assertEquals(ProviderSettings.OLLAMA, snap.dialogue());
        assertEquals("http://10.0.0.5:11434", snap.ollamaBaseUrl());
        assertEquals("mine:latest", snap.ollamaModel());
    }

    @Test
    void legacyDialogueKeyStillWins() {
        ModelConfig.Snapshot snap = ModelEndpointResolve.resolve(
                ProviderSettings.OPENAI,
                "http://127.0.0.1:11434/v1",
                ProviderSettings.DEFAULT_OLLAMA_MODEL,
                ProviderSettings.DEFAULT_KEY_ENV,
                "canned",
                "",
                30,
                120,
                ProviderSettings.OLLAMA,
                "",
                ProviderSettings.DEFAULT_OLLAMA_URL,
                ProviderSettings.DEFAULT_OLLAMA_MODEL,
                true,
                "https://api.example.com/v1",
                "your-cloud-model",
                ProviderSettings.DEFAULT_KEY_ENV);
        assertEquals(ProviderSettings.OLLAMA, snap.dialogue());
        assertEquals(ProviderSettings.DEFAULT_OLLAMA_URL, snap.ollamaBaseUrl());
    }

    @Test
    void cloudFallbackAliasBecomesCanned() {
        ModelConfig.Snapshot snap = ModelEndpointResolve.resolve(
                ProviderSettings.OPENAI,
                "http://127.0.0.1:11434/v1",
                "qwen",
                ProviderSettings.DEFAULT_KEY_ENV,
                "cloud",
                "",
                30,
                120,
                "",
                "",
                ProviderSettings.DEFAULT_OLLAMA_URL,
                ProviderSettings.DEFAULT_OLLAMA_MODEL,
                true,
                "https://api.example.com/v1",
                "your-cloud-model",
                ProviderSettings.DEFAULT_KEY_ENV);
        assertEquals("canned", snap.fallback());
    }
}
