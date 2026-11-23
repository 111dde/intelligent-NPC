package com.example.ollamanpc.config;

import com.example.ollamanpc.ai.model.ProviderSettings;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Installation-level model settings. This file is not copied with a world.
 * The API key itself is never stored here — only the environment variable name.
 */
public final class ModelConfig {

    public static final ModConfigSpec SPEC;

    private static final ModConfigSpec.ConfigValue<String> DIALOGUE_PROVIDER;
    private static final ModConfigSpec.ConfigValue<String> SUMMARIZE_PROVIDER;
    private static final ModConfigSpec.ConfigValue<String> FALLBACK;
    private static final ModConfigSpec.ConfigValue<String> OLLAMA_BASE_URL;
    private static final ModConfigSpec.ConfigValue<String> OLLAMA_MODEL;
    private static final ModConfigSpec.BooleanValue CLOUD_ENABLED;
    private static final ModConfigSpec.ConfigValue<String> CLOUD_BASE_URL;
    private static final ModConfigSpec.ConfigValue<String> CLOUD_MODEL;
    private static final ModConfigSpec.ConfigValue<String> API_KEY_ENV;
    private static final ModConfigSpec.IntValue TIMEOUT_SECONDS;
    private static final ModConfigSpec.IntValue COLD_START_SECONDS;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.comment("Which model serves each task. A failed call tries fallback once, then a canned line.")
                .push("model");
        DIALOGUE_PROVIDER = builder
                .comment("ollama or openai_compatible")
                .define("dialogue", ProviderSettings.OLLAMA);
        SUMMARIZE_PROVIDER = builder
                .comment("Provider used when compressing memory")
                .define("summarize", ProviderSettings.OLLAMA);
        FALLBACK = builder
                .comment("none or canned skips the spare model. cloud tries the cloud provider once. Every failure still ends on a canned line.")
                .define("fallback", "none");
        TIMEOUT_SECONDS = builder
                .comment("Reply timeout in seconds. Connection timeout stays 10 seconds.")
                .defineInRange("timeoutSeconds", 30, 5, 600);
        COLD_START_SECONDS = builder
                .comment("First local-model call may wait this long, so a weight pull is not cut off at timeoutSeconds.")
                .defineInRange("coldStartSeconds", 120, 5, 600);

        builder.push("ollama");
        OLLAMA_BASE_URL = builder.comment("Ollama base URL, no trailing slash")
                .define("baseUrl", ProviderSettings.DEFAULT_OLLAMA_URL);
        OLLAMA_MODEL = builder.comment("Model name exactly as shown by 'ollama list'")
                .define("model", ProviderSettings.DEFAULT_OLLAMA_MODEL);
        builder.pop();

        builder.push("cloud");
        CLOUD_ENABLED = builder
                .comment("Off until you point this at your own OpenAI-compatible endpoint")
                .define("enabled", false);
        CLOUD_BASE_URL = builder
                .comment("Base URL including /v1, no trailing slash")
                .define("baseUrl", "https://api.example.com/v1");
        CLOUD_MODEL = builder.define("model", "your-cloud-model");
        API_KEY_ENV = builder
                .comment("Name of the environment variable that holds the key. The key is never written here.")
                .define("apiKeyEnv", ProviderSettings.DEFAULT_KEY_ENV);
        builder.pop();

        builder.pop();
        SPEC = builder.build();
    }

    public static Snapshot snapshot() {
        if (!SPEC.isLoaded()) {
            return defaults();
        }
        return new Snapshot(
                DIALOGUE_PROVIDER.get(),
                SUMMARIZE_PROVIDER.get(),
                FALLBACK.get(),
                OLLAMA_BASE_URL.get(),
                OLLAMA_MODEL.get(),
                CLOUD_ENABLED.get(),
                CLOUD_BASE_URL.get(),
                CLOUD_MODEL.get(),
                API_KEY_ENV.get(),
                TIMEOUT_SECONDS.get(),
                COLD_START_SECONDS.get());
    }

    public static Snapshot defaults() {
        return new Snapshot(
                ProviderSettings.OLLAMA,
                ProviderSettings.OLLAMA,
                "none",
                ProviderSettings.DEFAULT_OLLAMA_URL,
                ProviderSettings.DEFAULT_OLLAMA_MODEL,
                false,
                "https://api.example.com/v1",
                "your-cloud-model",
                ProviderSettings.DEFAULT_KEY_ENV,
                30,
                120);
    }

    public record Snapshot(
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

    private ModelConfig() {
    }
}
