package com.example.nexusmind.ai.model;

import com.example.nexusmind.NexusMindMod;
import com.example.nexusmind.config.PlayerModelFiles;
import com.example.nexusmind.config.PlayerModelOverlay;
import com.example.nexusmind.config.PlayerModelPrefs;

import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

/** Picks one provider. The fallback chain lives in {@link DialogueChain}, not here. */
public final class ModelRouter {

    public static final Function<String, String> ENV = System::getenv;

    public static Route choose(Purpose purpose, ProviderSettings settings, Function<String, String> keys) {
        return choose(purpose, settings, keys, PlayerModelPrefs.empty());
    }

    public static Route choose(Purpose purpose, ProviderSettings settings, Function<String, String> keys,
                               PlayerModelPrefs prefs) {
        String providerId = settings.providerFor(purpose);
        if (ProviderSettings.OPENAI.equals(providerId)) {
            String base = settings.cloudBaseUrl();
            if (base == null || base.isBlank()) {
                return Route.failure(providerId, ErrorKind.CLOUD_DISABLED);
            }
            // Prefs / UI key first; env var second. Blank is fine for local gateways.
            String key = PlayerModelOverlay.resolveApiKey(prefs, settings, keys);
            return new Route(providerId, base, settings.cloudModel(), key, null);
        }
        if (!ProviderSettings.OLLAMA.equals(providerId)) {
            return Route.failure(providerId, ErrorKind.UNKNOWN);
        }
        return new Route(providerId, settings.ollamaBaseUrl(), settings.ollamaModel(), "", null);
    }

    public static CompletableFuture<ChatResponse> chat(ChatRequest request) {
        return chat(request, ModelSettings.current(), ENV, PlayerModelFiles.current());
    }

    public static CompletableFuture<ChatResponse> chat(ChatRequest request, ProviderSettings settings,
                                                       Function<String, String> keys) {
        return chat(request, settings, keys, PlayerModelPrefs.empty());
    }

    public static CompletableFuture<ChatResponse> chat(ChatRequest request, ProviderSettings settings,
                                                       Function<String, String> keys, PlayerModelPrefs prefs) {
        Route route = choose(request.purpose(), settings, keys, prefs);
        if (!route.ok()) {
            NexusMindMod.LOGGER.info("[NexusMind] route {}", route.logLine(request.purpose(), 0L));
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
            NexusMindMod.LOGGER.info("[NexusMind] route {}", route.logLine(request.purpose(), latency, fallbackUsed));
            if (ProviderSettings.OLLAMA.equals(route.providerId())) {
                ColdStart.markWarmed();
            }
            return response.latencyMs() > 0 ? response : response.withLatency(latency);
        });
    }

    public static CompletableFuture<ChatResponse> health(ProviderSettings settings, Function<String, String> keys) {
        return health(settings, keys, PlayerModelPrefs.empty());
    }

    public static CompletableFuture<ChatResponse> health(ProviderSettings settings, Function<String, String> keys,
                                                         PlayerModelPrefs prefs) {
        Route route = choose(Purpose.DIALOGUE, settings, keys, prefs);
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

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private ModelRouter() {
    }
}
