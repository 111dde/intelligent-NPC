package com.example.nexusmind.client.voice;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * Offline TTS fallback. Windows uses System.Speech via PowerShell;
 * other OS: no-op failure so callers can skip quietly.
 */
public final class SystemTtsFallback {

    public static CompletableFuture<Void> speak(String text) {
        if (text == null || text.isBlank()) {
            return CompletableFuture.completedFuture(null);
        }
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (!os.contains("win")) {
            return CompletableFuture.failedFuture(new UnsupportedOperationException("no system tts"));
        }
        return CompletableFuture.runAsync(() -> {
            try {
                String b64 = Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
                String script = "Add-Type -AssemblyName System.Speech; "
                        + "$s = New-Object System.Speech.Synthesis.SpeechSynthesizer; "
                        + "$t = [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String('" + b64 + "')); "
                        + "$s.Speak($t);";
                ProcessBuilder pb = new ProcessBuilder(
                        "powershell.exe", "-NoProfile", "-NonInteractive", "-Command", script);
                pb.redirectErrorStream(true);
                Process process = pb.start();
                int code = process.waitFor();
                if (code != 0) {
                    throw new IllegalStateException("system tts exit " + code);
                }
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
    }

    private SystemTtsFallback() {
    }
}
