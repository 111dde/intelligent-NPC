package com.example.nexusmind.client;

import com.example.nexusmind.NexusMindMod;
import com.example.nexusmind.entity.AiNpcEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

import javax.annotation.Nullable;

/**
 * Local-only dialogue close-up: mild FOV zoom + frame the full body.
 * Other players are unaffected. Restored when {@link #end()} runs.
 */
@EventBusSubscriber(modid = NexusMindMod.MODID, value = Dist.CLIENT)
public final class DialogueCloseup {

    /** Mild zoom so the whole companion stays in frame between the panels. */
    private static final float FOV_ZOOM = 0.88F;
    private static final float FOV_LERP = 0.2F;

    private static boolean active;
    private static int focusEntityId = -1;
    private static float zoomProgress;

    public static void begin(AiNpcEntity npc) {
        if (npc == null) {
            return;
        }
        active = true;
        focusEntityId = npc.getId();
    }

    public static void end() {
        active = false;
        focusEntityId = -1;
    }

    public static boolean isActive() {
        return active;
    }

    public static boolean focuses(Entity entity) {
        return active && entity != null && entity.getId() == focusEntityId;
    }

    /** Kept near 1.0 — full-body framing, not a giant bust shot. */
    public static float focusScale() {
        return 1.0F + 0.06F * zoomProgress;
    }

    @Nullable
    static AiNpcEntity focusedNpc() {
        Minecraft minecraft = Minecraft.getInstance();
        if (!active || minecraft.level == null || focusEntityId < 0) {
            return null;
        }
        return minecraft.level.getEntity(focusEntityId) instanceof AiNpcEntity npc ? npc : null;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        float target = active ? 1.0F : 0.0F;
        zoomProgress += (target - zoomProgress) * FOV_LERP;
        if (Math.abs(zoomProgress - target) < 0.001F) {
            zoomProgress = target;
        }

        if (!active) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        AiNpcEntity npc = focusedNpc();
        if (npc == null || npc.isRemoved()) {
            return;
        }
        // Aim at mid-torso so feet-to-head fit the clear middle band.
        double dx = npc.getX() - minecraft.player.getX();
        double dz = npc.getZ() - minecraft.player.getZ();
        double dy = (npc.getY() + npc.getBbHeight() * 0.55D)
                - (minecraft.player.getY() + minecraft.player.getEyeHeight());
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
        float pitch = (float) (-(Mth.atan2(dy, horizontal) * (180.0D / Math.PI)));
        minecraft.player.setYRot(yaw);
        minecraft.player.setXRot(Mth.clamp(pitch, -25.0F, 25.0F));
        minecraft.player.yRotO = yaw;
        minecraft.player.xRotO = minecraft.player.getXRot();
    }

    @SubscribeEvent
    public static void onFov(ViewportEvent.ComputeFov event) {
        if (zoomProgress <= 0.001F) {
            return;
        }
        float zoom = Mth.lerp(zoomProgress, 1.0F, FOV_ZOOM);
        event.setFOV(event.getFOV() * zoom);
    }

    private DialogueCloseup() {
    }
}
