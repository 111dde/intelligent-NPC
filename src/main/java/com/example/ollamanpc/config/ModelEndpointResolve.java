package com.example.ollamanpc.config;

import com.example.ollamanpc.ai.model.ProviderSettings;

/**
 * Pure merge of protocol-first keys with legacy ollama/cloud blocks.
 * No NeoForge types, so unit tests can call it without loading ModConfigSpec.
 */
public final class ModelEndpointResolve {

    public static ModelConfig.Snapshot defaults() {
        return new ModelConfig.Snapshot(
                ProviderSettings.OPENAI,
                ProviderSettings.OPENAI,
                "canned",
                ProviderSettings.DEFAULT_OLLAMA_URL,
                ProviderSettings.DEFAULT_OLLAMA_MODEL,
                true,
                "http://127.0.0.1:11434/v1",
                ProviderSettings.DEFAULT_OLLAMA_MODEL,
                ProviderSettings.DEFAULT_KEY_ENV,
                30,
                120);
    }

    public static ModelConfig.Snapshot resolve(
            String protocol,
            String baseUrl,
            String model,
            String apiKeyEnv,
            String fallback,
            String summarizeProtocol,
            int timeoutSeconds,
            int coldStartSeconds,
            String legacyDialogue,
            String legacySummarize,
            String ollamaBaseUrl,
            String ollamaModel,
            boolean cloudEnabled,
            String cloudBaseUrl,
            String cloudModel,
            String legacyApiKeyEnv) {
        String primary = blankTo(protocol, ProviderSettings.OPENAI);
        if (legacyDialogue != null && !legacyDialogue.isBlank()) {
            primary = legacyDialogue;
        }

        boolean primaryLooksDefaultOpenAi =
                ProviderSettings.OPENAI.equals(primary)
                        && "http://127.0.0.1:11434/v1".equals(baseUrl)
                        && ProviderSettings.DEFAULT_OLLAMA_MODEL.equals(model)
                        && (legacyDialogue == null || legacyDialogue.isBlank());

        String endpointUrl = baseUrl;
        String endpointModel = model;
        String keyEnv = blankTo(apiKeyEnv, ProviderSettings.DEFAULT_KEY_ENV);

        if (primaryLooksDefaultOpenAi && customized(ollamaBaseUrl, ProviderSettings.DEFAULT_OLLAMA_URL)) {
            primary = ProviderSettings.OLLAMA;
            endpointUrl = ollamaBaseUrl;
            endpointModel = ollamaModel;
        } else if (primaryLooksDefaultOpenAi
                && cloudEnabled
                && customized(cloudBaseUrl, "https://api.example.com/v1")) {
            primary = ProviderSettings.OPENAI;
            endpointUrl = cloudBaseUrl;
            endpointModel = cloudModel;
            keyEnv = blankTo(legacyApiKeyEnv, keyEnv);
        } else if (ProviderSettings.OLLAMA.equals(primary)
                && ("http://127.0.0.1:11434/v1".equals(baseUrl)
                || baseUrl == null
                || baseUrl.isBlank())) {
            endpointUrl = blankTo(ollamaBaseUrl, ProviderSettings.DEFAULT_OLLAMA_URL);
            endpointModel = blankTo(ollamaModel, model);
        }

        String summarize = summarizeProtocol == null || summarizeProtocol.isBlank()
                ? (legacySummarize == null || legacySummarize.isBlank() ? primary : legacySummarize)
                : summarizeProtocol;
        String fb = blankTo(fallback, "canned");
        if ("cloud".equalsIgnoreCase(fb)) {
            fb = "canned";
        }

        String ollamaUrl = ProviderSettings.OLLAMA.equals(primary) ? endpointUrl : ollamaBaseUrl;
        String ollamaName = ProviderSettings.OLLAMA.equals(primary) ? endpointModel : ollamaModel;
        String openAiUrl = ProviderSettings.OPENAI.equals(primary) ? endpointUrl : cloudBaseUrl;
        String openAiModel = ProviderSettings.OPENAI.equals(primary) ? endpointModel : cloudModel;

        return new ModelConfig.Snapshot(
                primary,
                summarize,
                fb,
                blankTo(ollamaUrl, ProviderSettings.DEFAULT_OLLAMA_URL),
                blankTo(ollamaName, ProviderSettings.DEFAULT_OLLAMA_MODEL),
                true,
                blankTo(openAiUrl, "http://127.0.0.1:11434/v1"),
                blankTo(openAiModel, ProviderSettings.DEFAULT_OLLAMA_MODEL),
                keyEnv,
                timeoutSeconds,
                coldStartSeconds);
    }

    private static String blankTo(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private static boolean customized(String value, String builtIn) {
        return value != null && !value.isBlank() && !builtIn.equals(value);
    }

    private ModelEndpointResolve() {
    }
}
