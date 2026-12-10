package com.example.ollamanpc.client.voice;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VoiceSupportTest {

    @Test
    void cacheKeyStableForSameVoiceAndText() {
        assertEquals(VoiceCache.key("alloy", "你好"), VoiceCache.key("alloy", "你好"));
        VoiceCache cache = new VoiceCache();
        cache.put("alloy", "hi", new byte[]{1, 2, 3});
        assertTrue(cache.get("alloy", "hi").isPresent());
        assertTrue(cache.get("nova", "hi").isEmpty());
    }

    @Test
    void asrParsesJsonTextField() {
        assertEquals("hello there", AsrClient.parseText("{\"text\":\"hello there\"}"));
        assertEquals("plain", AsrClient.parseText("plain"));
    }

    @Test
    void wavHeaderLooksValid() {
        byte[] pcm = new byte[320];
        byte[] wav = MicrophoneRecorder.toWav(pcm, MicrophoneRecorder.FORMAT);
        assertTrue(MicrophoneRecorder.looksLikeWav(wav));
        assertTrue(wav.length > 44);
    }

    @Test
    void asrMaxMsClamps() {
        assertEquals(8000, MicrophoneRecorder.clampMaxMs(8));
        assertEquals(2000, MicrophoneRecorder.clampMaxMs(1));
        assertEquals(20000, MicrophoneRecorder.clampMaxMs(60));
        assertEquals(5000, MicrophoneRecorder.clampMaxMs(5000));
    }

    @Test
    void samplePeakReadsPcm() {
        byte[] silent = new byte[4];
        assertEquals(0f, MicrophoneRecorder.samplePeak(silent, 4), 0.001f);
        byte[] loud = new byte[]{(byte) 0x00, (byte) 0x7F, 0x00, 0x00};
        assertTrue(MicrophoneRecorder.samplePeak(loud, 4) > 0.5f);
    }

    @Test
    void tooShortRejectsTapLengthAudio() {
        assertTrue(MicrophoneRecorder.isTooShort(new byte[8]));
        assertTrue(MicrophoneRecorder.isTooShort(new byte[MicrophoneRecorder.minPcmBytes() - 2]));
        assertTrue(!MicrophoneRecorder.isTooShort(new byte[MicrophoneRecorder.minPcmBytes()]));
        assertTrue(MicrophoneRecorder.minPcmBytes()
                >= (int) (MicrophoneRecorder.FORMAT.getSampleRate()
                * MicrophoneRecorder.FORMAT.getFrameSize() * 0.3));
    }
}
