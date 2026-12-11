package com.example.ollamanpc;

import com.example.ollamanpc.ai.RequestBudget;
import com.example.ollamanpc.ai.model.ErrorKind;
import com.example.ollamanpc.ai.model.ModelErrorMessages;
import com.example.ollamanpc.ai.model.ModelRouter;
import com.example.ollamanpc.ai.model.ProviderSettings;
import com.example.ollamanpc.ai.model.Purpose;
import com.example.ollamanpc.ai.model.Route;
import com.example.ollamanpc.config.PlayerModelPrefs;
import com.example.ollamanpc.persona.PersonaRegistry;
import com.example.ollamanpc.world.BoundPlayerGate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Cross-cutting checks for 0.8.2 stability gates that stay free of Minecraft runtime.
 */
class StabilitySuiteTest {

    @AfterEach
    void resetBudget() {
        RequestBudget.reset();
    }

    @Test
    void failureKindsMapToReadableMessageKeys() {
        assertEquals("message.ollamanpc.model.unreachable_local",
                ModelErrorMessages.key(ProviderSettings.OLLAMA, ErrorKind.UNREACHABLE));
        assertEquals("message.ollamanpc.model.unreachable_cloud",
                ModelErrorMessages.key(ProviderSettings.OPENAI, ErrorKind.UNREACHABLE));
        assertEquals("message.ollamanpc.model.auth",
                ModelErrorMessages.key(ProviderSettings.OPENAI, ErrorKind.AUTH));
        assertEquals("message.ollamanpc.model.missing_key",
                ModelErrorMessages.key(ProviderSettings.OPENAI, ErrorKind.MISSING_KEY));
        assertEquals("message.ollamanpc.model.http",
                ModelErrorMessages.key(ProviderSettings.OPENAI, ErrorKind.HTTP));
        assertEquals("message.ollamanpc.model.bad_response",
                ModelErrorMessages.key(ProviderSettings.OPENAI, ErrorKind.BAD_RESPONSE));
        assertEquals("message.ollamanpc.model.cloud_disabled",
                ModelErrorMessages.key(ProviderSettings.OPENAI, ErrorKind.CLOUD_DISABLED));
        assertEquals("message.ollamanpc.model.unknown",
                ModelErrorMessages.key(ProviderSettings.OPENAI, ErrorKind.UNKNOWN));
    }

    @Test
    void blankCloudUrlFailsRouteWithoutThrowing() {
        ProviderSettings settings = new ProviderSettings(
                ProviderSettings.OPENAI, ProviderSettings.OPENAI, "canned",
                "http://127.0.0.1:11434", "qwen",
                "", "model",
                true, "OLLAMA_NPC_API_KEY", 30, 120);
        Route route = ModelRouter.choose(Purpose.DIALOGUE, settings, name -> "sk");
        assertFalse(route.ok());
        assertEquals(ErrorKind.CLOUD_DISABLED, route.error());
    }

    @Test
    void legacyPersonaIdMigratesToAevira() {
        assertEquals("aevira", PersonaRegistry.canonicalize(null));
        assertEquals("aevira", PersonaRegistry.canonicalize(""));
        assertEquals("aevira", PersonaRegistry.canonicalize("frasnow"));
        assertEquals("aevira", PersonaRegistry.get("frasnow").id());
        assertEquals("艾薇拉", PersonaRegistry.get("frasnow").displayName());
        assertTrue(PersonaRegistry.exists("frasnow"));
        assertTrue(PersonaRegistry.isBuiltin("frasnow"));
    }

    @Test
    void voiceDefaultsOffSoTextPathStaysPrimary() {
        PlayerModelPrefs empty = PlayerModelPrefs.empty();
        assertFalse(empty.ttsEnabled());
        assertFalse(empty.asrEnabled());
        assertFalse(empty.hasTtsEndpoint());
        assertFalse(empty.hasAsrEndpoint());
    }

    @Test
    void sharedVoiceEndpointUsesLlmUrlOnlyWhenShareEnabled() {
        PlayerModelPrefs shared = new PlayerModelPrefs(
                "http://127.0.0.1:11434/v1", "m", "",
                "", "", "", "", true,
                true, true, true, "tts-1", "whisper-1", 8);
        assertEquals("http://127.0.0.1:11434/v1", shared.resolvedTtsBaseUrl());
        assertEquals("http://127.0.0.1:11434/v1", shared.resolvedAsrBaseUrl());
        assertTrue(shared.hasTtsEndpoint());
        assertTrue(shared.hasAsrEndpoint());

        PlayerModelPrefs separate = new PlayerModelPrefs(
                "http://127.0.0.1:11434/v1", "m", "k",
                "", "", "", "", false,
                true, true, true, "tts-1", "whisper-1", 8);
        assertTrue(separate.resolvedTtsBaseUrl().isBlank());
        assertTrue(separate.resolvedAsrBaseUrl().isBlank());
        assertFalse(separate.hasTtsEndpoint());
        assertFalse(separate.hasAsrEndpoint());
    }

    @Test
    void prefsAndRouteLogsNeverLeakApiKey() {
        PlayerModelPrefs prefs = new PlayerModelPrefs(
                "http://example/v1", "m", "sk-secret-should-not-log",
                "", "", "", "", true,
                false, false, true, "tts-1", "whisper-1", 8);
        String safe = prefs.toSafeLogLine();
        assertFalse(safe.contains("sk-secret"));
        assertTrue(safe.contains("llmKey=set"));
        assertTrue(safe.contains("ttsKey=empty"));
        assertTrue(safe.contains("asrKey=empty"));

        Route route = new Route(ProviderSettings.OPENAI, "https://api.example/v1", "m",
                "sk-secret-should-not-log", null);
        String line = route.logLine(Purpose.DIALOGUE, 12L, true);
        assertFalse(line.contains("sk-secret"));
        assertTrue(line.contains("provider="));
    }

    @Test
    void requestBudgetHoldIsIdempotentOnDoubleRelease() {
        RequestBudget.limits(1, 12);
        RequestBudget.Hold hold = RequestBudget.tryAcquire(0);
        assertNotNull(hold);
        assertNull(RequestBudget.tryAcquire(0));
        hold.release();
        hold.release();
        assertNotNull(RequestBudget.tryAcquire(1));
    }

    @Test
    void authEnvLookupStillWorksForOpenAiCompatible() {
        ProviderSettings settings = new ProviderSettings(
                ProviderSettings.OPENAI, ProviderSettings.OPENAI, "canned",
                "http://127.0.0.1:11434", "qwen",
                "https://api.example.com/v1", "cloud-model",
                true, "OLLAMA_NPC_API_KEY", 30, 120);
        Route route = ModelRouter.choose(Purpose.DIALOGUE, settings,
                Map.of("OLLAMA_NPC_API_KEY", "sk-from-env")::get);
        assertTrue(route.ok());
        assertEquals("sk-from-env", route.apiKey());
    }

    @Test
    void multiplayerWriteGateAllowsOnlyBoundPlayer() {
        UUID a = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
        UUID b = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");
        assertTrue(BoundPlayerGate.mayWrite(a, null));
        assertTrue(BoundPlayerGate.mayWrite(a, a));
        assertFalse(BoundPlayerGate.mayWrite(b, a));
        assertFalse(BoundPlayerGate.mayWrite(null, a));
    }
}
