package com.example.nexusmind.client.voice;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Small in-memory cache for identical (voice, text) TTS payloads. */
public final class VoiceCache {

    private static final int MAX = 32;

    private final LinkedHashMap<String, byte[]> entries = new LinkedHashMap<>(MAX + 1, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, byte[]> eldest) {
            return size() > MAX;
        }
    };

    public synchronized Optional<byte[]> get(String voiceId, String text) {
        byte[] data = entries.get(key(voiceId, text));
        return data == null ? Optional.empty() : Optional.of(data);
    }

    public synchronized void put(String voiceId, String text, byte[] wav) {
        if (wav == null || wav.length == 0) {
            return;
        }
        entries.put(key(voiceId, text), wav);
    }

    static String key(String voiceId, String text) {
        String voice = voiceId == null || voiceId.isBlank() ? "default" : voiceId.trim();
        String body = text == null ? "" : text;
        return voice + "|" + sha256(body);
    }

    private static String sha256(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            return Integer.toHexString(text.hashCode());
        }
    }
}
