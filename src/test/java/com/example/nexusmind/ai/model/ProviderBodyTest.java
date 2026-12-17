package com.example.nexusmind.ai.model;

import com.example.nexusmind.ai.ChatTurn;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProviderBodyTest {

    @Test
    void ollamaJsonModeUsesFormat() {
        JsonObject plain = OllamaProvider.body("qwen", List.of(new ChatTurn("user", "你好")), false);
        assertFalse(plain.has("format"));
        JsonObject json = OllamaProvider.body("qwen", List.of(new ChatTurn("user", "你好")), true);
        assertEquals("json", json.get("format").getAsString());
    }

    @Test
    void openAiJsonModeUsesResponseFormatAndNotTheKey() {
        JsonObject body = OpenAiCompatibleProvider.body(
                "cloud-model", List.of(new ChatTurn("user", "你好")), true, 64);
        assertEquals("json_object", body.getAsJsonObject("response_format").get("type").getAsString());
        assertEquals(64, body.get("max_tokens").getAsInt());
        assertFalse(body.toString().contains("sk-"));
        assertEquals("Bearer sk-test", OpenAiCompatibleProvider.authorizationHeader("sk-test"));
    }

    @Test
    void statusAndConnectFailuresStayDistinct() {
        assertEquals(ErrorKind.AUTH, ErrorKind.fromStatus(401));
        assertEquals(ErrorKind.AUTH, ErrorKind.fromStatus(403));
        assertEquals(ErrorKind.HTTP, ErrorKind.fromStatus(500));
        assertEquals(ErrorKind.UNREACHABLE, ErrorKind.fromThrowable(new java.net.ConnectException("refused")));
    }

    @Test
    void redactorRemovesTheKeyFromAnErrorBody() {
        String logged = SecretRedactor.redact("token sk-test rejected", "sk-test");
        assertFalse(logged.contains("sk-test"));
        assertTrue(logged.contains("***"));
    }
}
