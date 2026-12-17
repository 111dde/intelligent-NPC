package com.example.nexusmind.ai.model;

import com.example.nexusmind.config.ModelConfig;
import com.example.nexusmind.config.ModConfig;
import com.example.nexusmind.config.PlayerModelFiles;
import com.example.nexusmind.config.PlayerModelOverlay;

/** Merges the installation model file with the legacy per-world [ollama] block. */
public final class ModelSettings {

    public static ProviderSettings current() {
        ModConfig.Snapshot legacy = ModConfig.snapshot();
        ModelConfig.Snapshot model = ModelConfig.snapshot();
        ProviderSettings merged = merge(legacy.baseUrl(), legacy.model(), legacy.timeoutSeconds(),
                new InstalledModel(model.dialogue(), model.summarize(), model.fallback(),
                        model.ollamaBaseUrl(), model.ollamaModel(),
                        model.cloudEnabled(), model.cloudBaseUrl(), model.cloudModel(),
                        model.apiKeyEnv(), model.timeoutSeconds(), model.coldStartSeconds()));
        return PlayerModelOverlay.apply(merged, PlayerModelFiles.current());
    }

    /**
     * A world that only customized the old [ollama] block keeps those values
     * while the new file is still at its defaults. Once the new file is edited,
     * it wins.
     */
    public static ProviderSettings merge(String legacyUrl, String legacyModel, int legacyTimeout,
                                         InstalledModel model) {
        String url = model.ollamaBaseUrl();
        String name = model.ollamaModel();
        int timeout = model.timeoutSeconds();
        if (ProviderSettings.DEFAULT_OLLAMA_URL.equals(url) && customized(legacyUrl, ProviderSettings.DEFAULT_OLLAMA_URL)) {
            url = legacyUrl;
        }
        if (ProviderSettings.DEFAULT_OLLAMA_MODEL.equals(name) && customized(legacyModel, ProviderSettings.DEFAULT_OLLAMA_MODEL)) {
            name = legacyModel;
        }
        // 120 was the old built-in default, so an untouched world file is not a choice.
        if (timeout == 30 && legacyTimeout > 0 && legacyTimeout != 30 && legacyTimeout != 120) {
            timeout = legacyTimeout;
        }
        return new ProviderSettings(
                model.dialogue(),
                model.summarize(),
                model.fallback(),
                url,
                name,
                model.cloudBaseUrl(),
                model.cloudModel(),
                model.cloudEnabled(),
                model.apiKeyEnv(),
                timeout,
                model.coldStartSeconds());
    }

    private static boolean customized(String value, String builtIn) {
        return value != null && !value.isBlank() && !builtIn.equals(value);
    }

    /** The common-config values, without pulling NeoForge into unit tests. */
    public record InstalledModel(
            String dialogue,
            String summarize,
            String fallback,
            String ollamaBaseUrl,
            String ollamaModel,
            boolean cloudEnabled,
            String cloudBaseUrl,
            String cloudModel,
            String apiKeyEnv,
            int timeoutSeconds,
            int coldStartSeconds
    ) {
    }

    private ModelSettings() {
    }
}
