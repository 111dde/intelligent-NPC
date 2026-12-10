package com.example.ollamanpc.client.voice;

import com.example.ollamanpc.OllamaNpcMod;
import com.example.ollamanpc.client.DialogueClient;
import com.example.ollamanpc.client.NpcDialogueScreen;
import com.example.ollamanpc.config.PlayerModelFiles;
import com.example.ollamanpc.config.PlayerModelPrefs;
import com.example.ollamanpc.entity.AiNpcEntity;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.HashSet;
import java.util.Set;

/**
 * PTT UX (0.7.1): hold to record with HUD meter, release → ASR → same chat path.
 * Works in-world and while the dialogue panel is open. Does not interrupt NPC TTS.
 */
@EventBusSubscriber(modid = OllamaNpcMod.MODID, value = Dist.CLIENT)
public final class VoiceInputHandler {

    private static final MicrophoneRecorder RECORDER = new MicrophoneRecorder();
    private static final Set<String> TOLD = new HashSet<>();

    private static boolean wasDown;
    private static boolean sessionActive;
    private static boolean busy;
    private static boolean endedByTimeout;

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            cancelRecording();
            wasDown = false;
            return;
        }
        if (!allowsPtt(minecraft)) {
            if (sessionActive) {
                cancelRecording();
            }
            wasDown = false;
            return;
        }

        boolean down = isPttDown(minecraft);
        if (sessionActive && RECORDER.isRecording()) {
            VoiceHud.showRecording(RECORDER.level(), RECORDER.progress());
        }

        if (down && !wasDown) {
            begin(minecraft);
        } else if (sessionActive && (RECORDER.hitTimeout() || RECORDER.timedOut())) {
            endedByTimeout = true;
            end(minecraft);
            down = false;
        } else if (!down && wasDown) {
            end(minecraft);
        }
        wasDown = down;
    }

    private static boolean allowsPtt(Minecraft minecraft) {
        if (minecraft.screen == null) {
            return true;
        }
        // Dual-channel: talk while reading the panel history.
        return minecraft.screen instanceof NpcDialogueScreen;
    }

    private static boolean isPttDown(Minecraft minecraft) {
        if (minecraft.screen == null) {
            return VoiceKeyMappings.PUSH_TO_TALK.isDown();
        }
        // Screens swallow KeyMapping updates; poll the bound key via GLFW.
        InputConstants.Key key = VoiceKeyMappings.PUSH_TO_TALK.getKey();
        long window = minecraft.getWindow().getWindow();
        if (key.getType() == InputConstants.Type.MOUSE) {
            return GLFWMouseDown(window, key.getValue());
        }
        return InputConstants.isKeyDown(window, key.getValue());
    }

    private static boolean GLFWMouseDown(long window, int button) {
        return org.lwjgl.glfw.GLFW.glfwGetMouseButton(window, button) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
    }

    private static void begin(Minecraft minecraft) {
        PlayerModelPrefs prefs = PlayerModelFiles.current();
        if (!prefs.asrEnabled()) {
            tipOnce(minecraft, "message.ollamanpc.voice.asr_disabled");
            return;
        }
        if (!prefs.hasAsrEndpoint() || prefs.resolvedAsrBaseUrl().isBlank()) {
            tipOnce(minecraft, "message.ollamanpc.voice.asr_unconfigured");
            return;
        }
        if (busy) {
            tipOnce(minecraft, "message.ollamanpc.voice.busy");
            return;
        }
        RECORDER.setMaxMs(prefs.asrMaxMs());
        endedByTimeout = false;
        if (!RECORDER.start()) {
            tipOnce(minecraft, "message.ollamanpc.voice.mic_failed");
            return;
        }
        sessionActive = true;
        VoiceHud.showRecording(0f, 0f);
    }

    private static void end(Minecraft minecraft) {
        if (!sessionActive && !RECORDER.isRecording()) {
            VoiceHud.clear();
            return;
        }
        sessionActive = false;
        boolean timedOut = endedByTimeout || RECORDER.hitTimeout();
        endedByTimeout = false;
        byte[] wav = RECORDER.stopToWav();
        if (wav.length == 0) {
            VoiceHud.clear();
            tipOnce(minecraft, "message.ollamanpc.voice.too_short");
            return;
        }
        if (busy) {
            VoiceHud.clear();
            return;
        }
        PlayerModelPrefs prefs = PlayerModelFiles.current();
        AiNpcEntity target = resolveTarget(minecraft);
        if (target == null) {
            VoiceHud.clear();
            tipOnce(minecraft, "message.ollamanpc.voice.no_target");
            return;
        }
        busy = true;
        VoiceHud.showRecognizing();
        if (timedOut && minecraft.player != null) {
            minecraft.player.displayClientMessage(
                    Component.translatable("message.ollamanpc.voice.timeout"), true);
        }
        int entityId = target.getId();
        AsrClient.transcribe(prefs, wav).whenComplete((text, error) -> minecraft.execute(() -> {
            busy = false;
            VoiceHud.clear();
            if (error != null || text == null || text.isBlank()) {
                OllamaNpcMod.LOGGER.warn("[OllamaNPC] asr failed: {}",
                        error == null ? "empty" : error.toString());
                if (minecraft.player != null) {
                    minecraft.player.displayClientMessage(
                            Component.translatable("message.ollamanpc.voice.asr_failed"), false);
                }
                return;
            }
            // User-side text enters the panel history via sendPlayerText (dual channel).
            DialogueClient.sendPlayerText(entityId, text);
        }));
    }

    private static void cancelRecording() {
        if (sessionActive || RECORDER.isRecording()) {
            RECORDER.stopToWav();
        }
        sessionActive = false;
        VoiceHud.clear();
    }

    private static AiNpcEntity resolveTarget(Minecraft minecraft) {
        Integer openId = DialogueClient.activeNpcId();
        if (openId != null && minecraft.level != null
                && minecraft.level.getEntity(openId) instanceof AiNpcEntity open) {
            return open;
        }
        if (minecraft.hitResult instanceof EntityHitResult hit
                && hit.getEntity() instanceof AiNpcEntity npc
                && minecraft.player != null
                && minecraft.player.distanceTo(npc) <= 10.0D) {
            return npc;
        }
        Entity pick = minecraft.crosshairPickEntity;
        if (pick instanceof AiNpcEntity npc
                && minecraft.player != null
                && minecraft.player.distanceTo(npc) <= 10.0D) {
            return npc;
        }
        if (minecraft.player == null || minecraft.level == null) {
            return null;
        }
        AABB box = minecraft.player.getBoundingBox().inflate(10.0D);
        AiNpcEntity nearest = null;
        double best = Double.MAX_VALUE;
        for (AiNpcEntity npc : minecraft.level.getEntitiesOfClass(AiNpcEntity.class, box)) {
            double dist = minecraft.player.distanceToSqr(npc);
            if (dist < best) {
                best = dist;
                nearest = npc;
            }
        }
        return nearest;
    }

    private static void tipOnce(Minecraft minecraft, String key) {
        if (minecraft.player == null || !TOLD.add(key)) {
            return;
        }
        minecraft.player.displayClientMessage(Component.translatable(key), false);
    }

    public static void resetTips() {
        TOLD.clear();
    }

    private VoiceInputHandler() {
    }
}
