package com.example.nexusmind.config;

import com.example.nexusmind.ai.model.ProviderSettings;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Installation-level model settings. Not copied with a world.
 * Protocol-first: pick openai_compatible or ollama, then baseUrl + model.
 * The API key itself is never stored — only the environment variable name.
 */
public final class ModelConfig {

    public static final ModConfigSpec SPEC;

    private static final ModConfigSpec.ConfigValue<String> PROTOCOL;
    private static final ModConfigSpec.ConfigValue<String> BASE_URL;
    private static final ModConfigSpec.ConfigValue<String> MODEL;
    private static final ModConfigSpec.ConfigValue<String> API_KEY_ENV;
    private static final ModConfigSpec.ConfigValue<String> FALLBACK;
    private static final ModConfigSpec.ConfigValue<String> SUMMARIZE_PROTOCOL;
    private static final ModConfigSpec.IntValue TIMEOUT_SECONDS;
    private static final ModConfigSpec.IntValue COLD_START_SECONDS;

    /** Old installs wrote these at [model] root. Still read when set. */
    private static final ModConfigSpec.ConfigValue<String> LEGACY_DIALOGUE;
    private static final ModConfigSpec.ConfigValue<String> LEGACY_SUMMARIZE;
    private static final ModConfigSpec.ConfigValue<String> OLLAMA_BASE_URL;
    private static final ModConfigSpec.ConfigValue<String> OLLAMA_MODEL;
    private static final ModConfigSpec.BooleanValue CLOUD_ENABLED;
    private static final ModConfigSpec.ConfigValue<String> CLOUD_BASE_URL;
    private static final ModConfigSpec.ConfigValue<String> CLOUD_MODEL;
    private static final ModConfigSpec.ConfigValue<String> LEGACY_API_KEY_ENV;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.comment(
                        "Protocol-first model endpoint. Local Ollama, cloud vendors, and gateways",
                        "all work if they speak the chosen protocol. Persona text is always injected by the mod.")
                .push("model");
        PROTOCOL = builder
                .comment("openai_compatible (recommended) or ollama (native /api/chat)")
                .define("protocol", ProviderSettings.OPENAI);
        BASE_URL = builder
                .comment(
                        "Endpoint base URL, no trailing slash.",
                        "OpenAI-compatible examples: http://127.0.0.1:11434/v1  or  https://api.deepseek.com/v1",
                        "Ollama native example: http://127.0.0.1:11434")
                .define("baseUrl", "http://127.0.0.1:11434/v1");
        MODEL = builder
                .comment("Model id as the endpoint expects it")
                .define("model", ProviderSettings.DEFAULT_OLLAMA_MODEL);
        API_KEY_ENV = builder
                .comment("Env var name that holds the API key. Leave unused for local endpoints that need no key.")
                .define("apiKeyEnv", ProviderSettings.DEFAULT_KEY_ENV);
        FALLBACK = builder
                .comment("none | canned. (cloud is accepted as an alias of canned for old files)")
                .define("fallback", "canned");
        SUMMARIZE_PROTOCOL = builder
                .comment("Protocol for memory summarize; blank = same as protocol")
                .define("summarizeProtocol", "");
        TIMEOUT_SECONDS = builder
                .comment("Reply timeout in seconds. Connection timeout stays 10 seconds.")
                .defineInRange("timeoutSeconds", 30, 5, 600);
        COLD_START_SECONDS = builder
                .comment("First local-model call may wait this long for weight load.")
                .defineInRange("coldStartSeconds", 120, 5, 600);

        LEGACY_DIALOGUE = builder
                .comment("Legacy: same as protocol. Prefer protocol.")
                .define("dialogue", "");
        LEGACY_SUMMARIZE = builder
                .comment("Legacy: same as summarizeProtocol. Prefer summarizeProtocol.")
                .define("summarize", "");

        builder.comment("Legacy ollama block. Used when protocol/baseUrl stay at defaults.").push("ollama");
        OLLAMA_BASE_URL = builder.define("baseUrl", ProviderSettings.DEFAULT_OLLAMA_URL);
        OLLAMA_MODEL = builder.define("model", ProviderSettings.DEFAULT_OLLAMA_MODEL);
        builder.pop();

        builder.comment("Legacy openai_compatible block (old [model.cloud]).").push("cloud");
        CLOUD_ENABLED = builder.define("enabled", true);
        CLOUD_BASE_URL = builder.define("baseUrl", "https://api.example.com/v1");
        CLOUD_MODEL = builder.define("model", "your-cloud-model");
        LEGACY_API_KEY_ENV = builder.define("apiKeyEnv", ProviderSettings.DEFAULT_KEY_ENV);
        builder.pop();

        builder.pop();
        SPEC = builder.build();
    }

    public static Snapshot snapshot() {
        if (!SPEC.isLoaded()) {
            return ModelEndpointResolve.defaults();
        }
        return ModelEndpointResolve.resolve(
                PROTOCOL.get(),
                BASE_URL.get(),
                MODEL.get(),
                API_KEY_ENV.get(),
                FALLBACK.get(),
                SUMMARIZE_PROTOCOL.get(),
                TIMEOUT_SECONDS.get(),
                COLD_START_SECONDS.get(),
                LEGACY_DIALOGUE.get(),
                LEGACY_SUMMARIZE.get(),
                OLLAMA_BASE_URL.get(),
                OLLAMA_MODEL.get(),
                CLOUD_ENABLED.get(),
                CLOUD_BASE_URL.get(),
                CLOUD_MODEL.get(),
                LEGACY_API_KEY_ENV.get());
    }

    public static Snapshot defaults() {
        return ModelEndpointResolve.defaults();
    }

    /** Same shape as before so ModelSettings / tests keep working. */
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
