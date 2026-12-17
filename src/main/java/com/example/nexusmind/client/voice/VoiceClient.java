package com.example.nexusmind.client.voice;

import com.example.nexusmind.NexusMindMod;
import com.example.nexusmind.config.PlayerModelFiles;
import com.example.nexusmind.config.PlayerModelPrefs;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * Client-side TTS entry. Text display is independent; failures never block chat.
 */
public final class VoiceClient {

    private static final VoiceCache CACHE = new VoiceCache();
    private static final WavPlayer PLAYER = new WavPlayer();
    private static volatile boolean muted;
    private static volatile boolean toldFailure;

    public static void onSpeech(int entityId, String text, String voiceId) {
        if (text == null || text.isBlank() || muted) {
            return;
        }
        PlayerModelPrefs prefs = PlayerModelFiles.current();
        if (!prefs.ttsEnabled()) {
            return;
        }
        String voice = voiceId == null ? "" : voiceId;
        CACHE.get(voice, text).ifPresentOrElse(
                wav -> playSafe(wav),
                () -> synthesizeThenPlay(prefs, text, voice));
    }

    private static void synthesizeThenPlay(PlayerModelPrefs prefs, String text, String voice) {
        if (prefs.hasTtsEndpoint() && !prefs.resolvedTtsBaseUrl().isBlank()) {
            TtsClient.synthesize(prefs, text, voice).whenComplete((wav, error) -> {
                if (error == null && wav != null) {
                    CACHE.put(voice, text, wav);
                    playSafe(wav);
                    return;
                }
                NexusMindMod.LOGGER.warn("[NexusMind] tts failed: {}",
                        error == null ? "empty" : error.toString());
                fallbackOrMute(prefs, text);
            });
            return;
        }
        fallbackOrMute(prefs, text);
    }

    private static void fallbackOrMute(PlayerModelPrefs prefs, String text) {
        if (prefs.systemTtsFallback()) {
            SystemTtsFallback.speak(text).whenComplete((ok, error) -> {
                if (error != null) {
                    failOnce();
                }
            });
            return;
        }
        failOnce();
    }

    private static void playSafe(byte[] wav) {
        try {
            PLAYER.play(wav);
        } catch (Exception e) {
            NexusMindMod.LOGGER.warn("[NexusMind] wav play failed", e);
            failOnce();
        }
    }

    private static void failOnce() {
        muted = true;
        if (toldFailure) {
            return;
        }
        toldFailure = true;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null) {
            minecraft.execute(() -> minecraft.player.displayClientMessage(
                    Component.translatable("message.nexusmind.voice.tts_failed"), false));
        }
    }

    /** Clears session mute after the player re-saves model config. */
    public static void clearMute() {
        muted = false;
        toldFailure = false;
    }

    private VoiceClient() {
    }
}
