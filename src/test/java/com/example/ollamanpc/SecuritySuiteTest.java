package com.example.ollamanpc;

import com.example.ollamanpc.ai.model.Purpose;
import com.example.ollamanpc.ai.model.Route;
import com.example.ollamanpc.ai.model.SecretRedactor;
import com.example.ollamanpc.config.PlayerModelPrefs;
import com.example.ollamanpc.security.DialoguePanelAccess;
import com.example.ollamanpc.security.SensitiveFieldNames;
import com.example.ollamanpc.world.BoundPlayerGate;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 0.8.3 security gates that stay free of Minecraft runtime. */
class SecuritySuiteTest {

    @Test
    void safeLogNeverContainsRawKeysAndReportsVoiceKeyPresence() {
        PlayerModelPrefs prefs = new PlayerModelPrefs(
                "http://example/v1", "m", "sk-llm-secret",
                "http://tts", "sk-tts-secret", "http://asr", "sk-asr-secret", false,
                true, true, true, "tts-1", "whisper-1", 8);
        String safe = prefs.toSafeLogLine();
        assertFalse(safe.contains("sk-llm"));
        assertFalse(safe.contains("sk-tts"));
        assertFalse(safe.contains("sk-asr"));
        assertTrue(safe.contains("llmKey=set"));
        assertTrue(safe.contains("ttsKey=set"));
        assertTrue(safe.contains("asrKey=set"));
    }

    @Test
    void routeLogLineOmitsApiKey() {
        Route route = new Route("openai_compatible", "https://api.example/v1", "m",
                "sk-should-not-appear", null);
        assertFalse(route.logLine(Purpose.DIALOGUE, 1L).contains("sk-should"));
    }

    @Test
    void secretRedactorMasksAndTruncates() {
        assertEquals("Bearer *** ok", SecretRedactor.redact("Bearer sk-abc ok", "sk-abc"));
        assertEquals("abcd", SecretRedactor.truncate("abcdefgh", 4));
    }

    @Test
    void nonBoundViewerDoesNotReceivePrivateHistory() {
        assertFalse(DialoguePanelAccess.mayOpenPrivatePanel(false));
        assertTrue(DialoguePanelAccess.mayOpenPrivatePanel(true));
        assertEquals("[]", DialoguePanelAccess.historyJsonForViewer(false, "[{\"role\":\"user\"}]"));
        assertEquals("[{\"role\":\"user\"}]",
                DialoguePanelAccess.historyJsonForViewer(true, "[{\"role\":\"user\"}]"));
        assertEquals("[]", DialoguePanelAccess.historyJsonForViewer(true, null));
    }

    @Test
    void boundWriteGateMatchesPanelPrivacy() {
        UUID owner = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
        UUID other = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");
        assertTrue(DialoguePanelAccess.mayOpenPrivatePanel(BoundPlayerGate.mayWrite(owner, owner)));
        assertFalse(DialoguePanelAccess.mayOpenPrivatePanel(BoundPlayerGate.mayWrite(other, owner)));
    }

    @Test
    void companionDataKeyNamesAreNotSensitive() {
        // Mirrors CompanionData KEY_* string values (world save contract).
        List<String> worldKeys = List.of(
                "Spawned", "CompanionUuid", "BoundPlayerUuid", "Dimension", "HasLocation",
                "LastX", "LastY", "LastZ", "LastSeenGameTime", "BoundPlayerNearby",
                "PendingUneasy", "AffinityTold", "Places");
        for (String key : worldKeys) {
            assertFalse(SensitiveFieldNames.isForbiddenSaveOrLogField(key), key);
        }
        assertTrue(SensitiveFieldNames.isForbiddenSaveOrLogField("apiKey"));
        assertTrue(SensitiveFieldNames.isForbiddenSaveOrLogField("llmApiKey"));
        assertTrue(SensitiveFieldNames.isForbiddenSaveOrLogField("Authorization"));
    }
}
