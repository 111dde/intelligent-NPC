package com.example.ollamanpc.config;

import com.example.ollamanpc.ai.model.ProviderSettings;

/**
 * Applies installation-local player prefs on top of the common ModelConfig snapshot.
 * Pure logic for unit tests.
 */
public final class PlayerModelOverlay {

    public static ProviderSettings apply(ProviderSettings base, PlayerModelPrefs prefs) {
        if (base == null) {
            return null;
        }
        if (prefs == null || !prefs.hasLlmOverride()) {
            return base;
        }

        String url = prefs.llmBaseUrl().isBlank() ? base.cloudBaseUrl() : prefs.llmBaseUrl();
        String model = prefs.llmModel().isBlank() ? base.cloudModel() : prefs.llmModel();
        // Simple UI always speaks OpenAI-compatible; empty key is fine for local gateways.
        return new ProviderSettings(
                ProviderSettings.OPENAI,
                ProviderSettings.OPENAI.equals(base.summarizeProvider())
                        ? ProviderSettings.OPENAI
                        : base.summarizeProvider(),
                base.fallback(),
                base.ollamaBaseUrl(),
                base.ollamaModel(),
                url,
                model.isBlank() ? ProviderSettings.DEFAULT_OLLAMA_MODEL : model,
                true,
                base.apiKeyEnv(),
                base.timeoutSeconds(),
                base.coldStartSeconds());
    }

    /**
     * Prefs key wins; otherwise fall back to the env lookup name from settings.
     */
    public static String resolveApiKey(PlayerModelPrefs prefs, ProviderSettings settings,
                                       java.util.function.Function<String, String> env) {
        if (prefs != null && !prefs.llmApiKey().isBlank()) {
            return prefs.llmApiKey();
        }
        if (settings == null || env == null) {
            return "";
        }
        String fromEnv = env.apply(settings.apiKeyEnv());
        return fromEnv == null ? "" : fromEnv;
    }

    private PlayerModelOverlay() {
    }
}
