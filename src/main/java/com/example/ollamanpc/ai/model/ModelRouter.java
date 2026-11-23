package com.example.ollamanpc.ai.model;

import com.example.ollamanpc.OllamaNpcMod;

import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

/** Picks one provider. The fallback chain lives in {@link DialogueChain}, not here. */
public final class ModelRouter {

    public static final Function<String, String> ENV = System::getenv;

    public static Route choose(Purpose purpose, ProviderSettings settings, Function<String, String> keys) {
        String providerId = settings.providerFor(purpose);
        if (ProviderSettings.OPENAI.equals(providerId)) {
            if (!settings.cloudEnabled()) {
                return Route.failure(providerId, ErrorKind.CLOUD_DISABLED);
            }
            String key = keys == null ? null : keys.apply(settings.apiKeyEnv());
            if (key == null || key.isBlank()) {
                return Route.failure(providerId, ErrorKind.MISSING_KEY);
            }
            return new Route(providerId, settings.cloudBaseUrl(), settings.cloudModel(), key, null);
        }
        if (!ProviderSettings.OLLAMA.equals(providerId)) {
            return Route.failure(providerId, ErrorKind.UNKNOWN);
        }
        return new Route(providerId, settings.ollamaBaseUrl(), settings.ollamaModel(), "", null);
    }

    public static CompletableFuture<ChatResponse> chat(ChatRequest request) {
        return chat(request, ModelSettings.current(), ENV);
    }

    public static CompletableFuture<ChatResponse> chat(ChatRequest request, ProviderSettings settings,
                                                       Function<String, String> keys) {
        Route route = choose(request.purpose(), settings, keys);
        if (!route.ok()) {
            OllamaNpcMod.LOGGER.info("[OllamaNPC] route {}", route.logLine(request.purpose(), 0L));
            return CompletableFuture.completedFuture(
                    ChatResponse.failure(route.providerId(), route.model(), route.error(), route.error().name()));
        }
        return invoke(route, request, false);
    }

    /** Sends a request that was already chosen. Does not pick a different provider. */
    public static CompletableFuture<ChatResponse> invoke(Route route, ChatRequest request, boolean fallbackUsed) {
        if (route == null || !route.ok()) {
            ErrorKind kind = route == null || route.error() == null ? ErrorKind.UNKNOWN : route.error();
            String providerId = route == null ? "" : route.providerId();
            return CompletableFuture.completedFuture(ChatResponse.failure(providerId, "", kind, kind.name()));
        }
        long started = System.nanoTime();
        return provider(route).chat(request).thenApply(response -> {
            long latency = response.latencyMs() > 0
                    ? response.latencyMs()
                    : (System.nanoTime() - started) / 1_000_000L;
            OllamaNpcMod.LOGGER.info("[OllamaNPC] route {}", route.logLine(request.purpose(), latency, fallbackUsed));
            if (ProviderSettings.OLLAMA.equals(route.providerId())) {
                ColdStart.markWarmed();
            }
            return response.latencyMs() > 0 ? response : response.withLatency(latency);
        });
    }

    public static CompletableFuture<ChatResponse> health(ProviderSettings settings, Function<String, String> keys) {
        Route route = choose(Purpose.DIALOGUE, settings, keys);
        if (!route.ok()) {
            return CompletableFuture.completedFuture(
                    ChatResponse.failure(route.providerId(), "", route.error(), route.error().name()));
        }
        return provider(route).health();
    }

    private static ModelProvider provider(Route route) {
        if (ProviderSettings.OPENAI.equals(route.providerId())) {
            return new OpenAiCompatibleProvider(route.baseUrl(), route.model(), route.apiKey());
        }
        return new OllamaProvider(route.baseUrl(), route.model());
    }

    private ModelRouter() {
    }
}
