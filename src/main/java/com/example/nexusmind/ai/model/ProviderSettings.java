package com.example.nexusmind.ai.model;

/** Plain routing settings. No Minecraft types, so the router can be unit-tested. */
public record ProviderSettings(
        String dialogueProvider,
        String summarizeProvider,
        String fallback,
        String ollamaBaseUrl,
        String ollamaModel,
        String cloudBaseUrl,
        String cloudModel,
        boolean cloudEnabled,
        String apiKeyEnv,
        int timeoutSeconds,
        int coldStartSeconds
) {
    public static final String OLLAMA = "ollama";
    public static final String OPENAI = "openai_compatible";
    public static final String DEFAULT_OLLAMA_URL = "http://127.0.0.1:11434";
    public static final String DEFAULT_OLLAMA_MODEL = "qwen2.5_7B:latest";
    public static final String DEFAULT_KEY_ENV = "OLLAMA_NPC_API_KEY";

    public ProviderSettings {
        dialogueProvider = blankTo(dialogueProvider, OLLAMA);
        summarizeProvider = blankTo(summarizeProvider, OLLAMA);
        fallback = blankTo(fallback, "none");
        ollamaBaseUrl = blankTo(ollamaBaseUrl, DEFAULT_OLLAMA_URL);
        ollamaModel = blankTo(ollamaModel, DEFAULT_OLLAMA_MODEL);
        cloudBaseUrl = cloudBaseUrl == null ? "" : cloudBaseUrl;
        cloudModel = cloudModel == null ? "" : cloudModel;
        apiKeyEnv = blankTo(apiKeyEnv, DEFAULT_KEY_ENV);
        timeoutSeconds = timeoutSeconds <= 0 ? 30 : timeoutSeconds;
        coldStartSeconds = coldStartSeconds <= 0 ? 120 : coldStartSeconds;
    }

    /** Same settings, but dialogue is forced onto another provider. */
    public ProviderSettings withDialogue(String provider) {
        return new ProviderSettings(
                provider, this.summarizeProvider, this.fallback,
                this.ollamaBaseUrl, this.ollamaModel,
                this.cloudBaseUrl, this.cloudModel,
                this.cloudEnabled, this.apiKeyEnv,
                this.timeoutSeconds, this.coldStartSeconds);
    }

    public String providerFor(Purpose purpose) {
        if (purpose == Purpose.SUMMARIZE) {
            return this.summarizeProvider;
        }
        return this.dialogueProvider;
    }

    private static String blankTo(String value, String fallbackValue) {
        return value == null || value.isBlank() ? fallbackValue : value.trim();
    }
}
