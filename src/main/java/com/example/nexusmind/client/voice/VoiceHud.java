package com.example.nexusmind.client.voice;

import com.example.nexusmind.NexusMindMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/**
 * Simple PTT meter: progress toward max length + mic level.
 * Drawn while recording or briefly while recognizing.
 */
@EventBusSubscriber(modid = NexusMindMod.MODID, value = Dist.CLIENT)
public final class VoiceHud {

    private static final int BAR_W = 120;
    private static final int BAR_H = 8;

    enum Phase {
        IDLE, RECORDING, RECOGNIZING
    }

    private static Phase phase = Phase.IDLE;
    private static float level;
    private static float progress;
    private static long recognizeUntil;

    static void showRecording(float levelValue, float progressValue) {
        phase = Phase.RECORDING;
        level = clamp01(levelValue);
        progress = clamp01(progressValue);
    }

    static void showRecognizing() {
        phase = Phase.RECOGNIZING;
        recognizeUntil = System.currentTimeMillis() + 2500L;
        level = 0f;
        progress = 1f;
    }

    static void clear() {
        phase = Phase.IDLE;
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        if (phase == Phase.IDLE) {
            return;
        }
        if (phase == Phase.RECOGNIZING && System.currentTimeMillis() > recognizeUntil) {
            phase = Phase.IDLE;
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        GuiGraphics graphics = event.getGuiGraphics();
        int screenW = minecraft.getWindow().getGuiScaledWidth();
        int screenH = minecraft.getWindow().getGuiScaledHeight();
        int x = screenW / 2 - BAR_W / 2;
        int y = screenH - 56;

        graphics.fill(x - 4, y - 14, x + BAR_W + 4, y + BAR_H + 6, 0xC0101018);
        Component label = Component.translatable(phase == Phase.RECORDING
                ? "message.nexusmind.voice.hud_recording"
                : "message.nexusmind.voice.hud_recognizing");
        graphics.drawCenteredString(minecraft.font, label, screenW / 2, y - 12, 0xFFE6E6E6);

        // Time progress (background + fill)
        graphics.fill(x, y, x + BAR_W, y + BAR_H, 0xFF303038);
        int fill = Math.round(BAR_W * progress);
        graphics.fill(x, y, x + fill, y + BAR_H, phase == Phase.RECORDING ? 0xFF55FFFF : 0xFF88AAFF);

        // Mic level as a thin accent under the bar
        int levelW = Math.round(BAR_W * level);
        graphics.fill(x, y + BAR_H + 1, x + levelW, y + BAR_H + 3, 0xFFE0A040);
    }

    private static float clamp01(float value) {
        if (value < 0f) {
            return 0f;
        }
        return Math.min(1f, value);
    }

    private VoiceHud() {
    }
}
