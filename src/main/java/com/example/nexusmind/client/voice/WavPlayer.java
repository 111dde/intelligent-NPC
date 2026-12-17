package com.example.nexusmind.client.voice;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.FloatControl;
import java.io.ByteArrayInputStream;

/** Plays WAV bytes on the local machine. Failures are swallowed by the caller. */
public final class WavPlayer {

    private Clip current;

    public synchronized void play(byte[] wav) throws Exception {
        if (wav == null || wav.length == 0) {
            return;
        }
        stop();
        try (AudioInputStream stream = AudioSystem.getAudioInputStream(new ByteArrayInputStream(wav))) {
            AudioFormat format = stream.getFormat();
            DataLine.Info info = new DataLine.Info(Clip.class, format);
            Clip clip = (Clip) AudioSystem.getLine(info);
            clip.open(stream);
            if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
                gain.setValue(Math.max(gain.getMinimum(), -6.0f));
            }
            this.current = clip;
            clip.start();
        }
    }

    public synchronized void stop() {
        if (this.current != null) {
            try {
                this.current.stop();
                this.current.close();
            } catch (Exception ignored) {
            }
            this.current = null;
        }
    }
}
