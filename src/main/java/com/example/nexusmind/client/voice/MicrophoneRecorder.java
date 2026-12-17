package com.example.nexusmind.client.voice;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.TargetDataLine;
import java.io.ByteArrayOutputStream;
import java.util.Arrays;

/** Push-to-talk PCM capture. Produces a mono 16-bit WAV on stop. */
public final class MicrophoneRecorder {

    public static final AudioFormat FORMAT = new AudioFormat(16000f, 16, 1, true, false);
    public static final int DEFAULT_MAX_MS = 8000;
    public static final int MIN_MAX_MS = 2000;
    public static final int ABS_MAX_MS = 20000;
    /** Clips shorter than this are treated as accidental taps (about 400 ms). */
    public static final int MIN_MS = 400;

    private TargetDataLine line;
    private Thread worker;
    private final ByteArrayOutputStream pcm = new ByteArrayOutputStream();
    private volatile boolean recording;
    private volatile long startedAt;
    private volatile int maxMs = DEFAULT_MAX_MS;
    private volatile float peakLevel;
    private volatile boolean hitTimeout;

    public void setMaxMs(int maxMs) {
        this.maxMs = Math.clamp(maxMs, MIN_MAX_MS, ABS_MAX_MS);
    }

    public int maxMs() {
        return this.maxMs;
    }

    public synchronized boolean start() {
        if (recording) {
            return true;
        }
        try {
            DataLine.Info info = new DataLine.Info(TargetDataLine.class, FORMAT);
            if (!AudioSystem.isLineSupported(info)) {
                return false;
            }
            line = (TargetDataLine) AudioSystem.getLine(info);
            line.open(FORMAT);
            line.start();
            pcm.reset();
            peakLevel = 0f;
            hitTimeout = false;
            recording = true;
            startedAt = System.currentTimeMillis();
            worker = new Thread(this::pump, "nexusmind-mic");
            worker.setDaemon(true);
            worker.start();
            return true;
        } catch (Exception e) {
            stopQuiet();
            return false;
        }
    }

    public synchronized byte[] stopToWav() {
        if (!recording && pcm.size() == 0) {
            return new byte[0];
        }
        recording = false;
        stopQuiet();
        byte[] raw = pcm.toByteArray();
        pcm.reset();
        if (isTooShort(raw)) {
            return new byte[0];
        }
        return toWav(raw, FORMAT);
    }

    /** True when PCM is shorter than {@link #MIN_MS} at the capture format. */
    static boolean isTooShort(byte[] pcmBytes) {
        return pcmBytes == null || pcmBytes.length < minPcmBytes();
    }

    static int minPcmBytes() {
        return (int) (FORMAT.getSampleRate() * FORMAT.getFrameSize() * (MIN_MS / 1000.0));
    }

    public boolean isRecording() {
        return recording;
    }

    public boolean timedOut() {
        return recording && System.currentTimeMillis() - startedAt >= maxMs;
    }

    public boolean hitTimeout() {
        return hitTimeout;
    }

    public long elapsedMs() {
        if (!recording && startedAt == 0L) {
            return 0L;
        }
        return Math.max(0L, System.currentTimeMillis() - startedAt);
    }

    /** 0..1 smoothed peak for the HUD meter. */
    public float level() {
        return peakLevel;
    }

    /** 0..1 progress toward max recording length. */
    public float progress() {
        return Math.min(1f, elapsedMs() / (float) maxMs);
    }

    private void pump() {
        byte[] buf = new byte[4096];
        while (recording && line != null) {
            int read = line.read(buf, 0, buf.length);
            if (read > 0) {
                synchronized (pcm) {
                    pcm.write(buf, 0, read);
                }
                peakLevel = Math.max(peakLevel * 0.85f, samplePeak(buf, read));
            }
            if (System.currentTimeMillis() - startedAt >= maxMs) {
                hitTimeout = true;
                recording = false;
                break;
            }
        }
    }

    static float samplePeak(byte[] buf, int length) {
        int frames = length / 2;
        if (frames <= 0) {
            return 0f;
        }
        int max = 0;
        for (int i = 0; i + 1 < length; i += 2) {
            int sample = (buf[i] & 0xff) | (buf[i + 1] << 8);
            max = Math.max(max, Math.abs(sample));
        }
        return Math.min(1f, max / 32768f);
    }

    private void stopQuiet() {
        recording = false;
        if (line != null) {
            try {
                line.stop();
                line.close();
            } catch (Exception ignored) {
            }
            line = null;
        }
        if (worker != null) {
            try {
                worker.join(200);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            worker = null;
        }
    }

    static byte[] toWav(byte[] pcmBytes, AudioFormat format) {
        int dataSize = pcmBytes.length;
        ByteArrayOutputStream out = new ByteArrayOutputStream(44 + dataSize);
        int sampleRate = (int) format.getSampleRate();
        int channels = format.getChannels();
        int bits = format.getSampleSizeInBits();
        int byteRate = sampleRate * channels * bits / 8;
        writeString(out, "RIFF");
        writeInt(out, 36 + dataSize);
        writeString(out, "WAVE");
        writeString(out, "fmt ");
        writeInt(out, 16);
        writeShort(out, (short) 1);
        writeShort(out, (short) channels);
        writeInt(out, sampleRate);
        writeInt(out, byteRate);
        writeShort(out, (short) (channels * bits / 8));
        writeShort(out, (short) bits);
        writeString(out, "data");
        writeInt(out, dataSize);
        out.writeBytes(pcmBytes);
        return out.toByteArray();
    }

    private static void writeString(ByteArrayOutputStream out, String value) {
        out.writeBytes(value.getBytes());
    }

    private static void writeInt(ByteArrayOutputStream out, int value) {
        out.write(value & 0xff);
        out.write((value >> 8) & 0xff);
        out.write((value >> 16) & 0xff);
        out.write((value >> 24) & 0xff);
    }

    private static void writeShort(ByteArrayOutputStream out, short value) {
        out.write(value & 0xff);
        out.write((value >> 8) & 0xff);
    }

    static boolean looksLikeWav(byte[] bytes) {
        return bytes != null && bytes.length >= 12
                && Arrays.equals(Arrays.copyOfRange(bytes, 0, 4), "RIFF".getBytes())
                && Arrays.equals(Arrays.copyOfRange(bytes, 8, 12), "WAVE".getBytes());
    }

    static int clampMaxMs(int secondsOrMs) {
        // Values under 100 are treated as seconds; larger values as milliseconds.
        int ms = secondsOrMs < 100 ? secondsOrMs * 1000 : secondsOrMs;
        return Math.clamp(ms, MIN_MAX_MS, ABS_MAX_MS);
    }
}
