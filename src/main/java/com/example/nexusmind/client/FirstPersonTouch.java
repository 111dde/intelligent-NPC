package com.example.nexusmind.client;

import com.example.nexusmind.NexusMindMod;
import com.example.nexusmind.ai.NpcInteractions;
import com.example.nexusmind.entity.AiNpcEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;

import javax.annotation.Nullable;

/**
 * Local first-person arm poses aimed at the companion's head / hand / face.
 * Only the acting player's client sees this; NPC body anim stays world-synced.
 */
@EventBusSubscriber(modid = NexusMindMod.MODID, value = Dist.CLIENT)
public final class FirstPersonTouch {

    private static final long DURATION_MS = 850L;

    @Nullable
    private static String action;
    private static long startMs;
    private static int targetEntityId = -1;

    public static void play(String reaction, @Nullable AiNpcEntity npc) {
        if (reaction == null || reaction.isBlank()) {
            return;
        }
        if (!NpcInteractions.PAT_HEAD.equals(reaction)
                && !NpcInteractions.HOLD_HAND.equals(reaction)
                && !NpcInteractions.TOUCH_FACE.equals(reaction)) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.getCameraType().isFirstPerson()) {
            action = reaction;
            startMs = System.currentTimeMillis();
            targetEntityId = npc == null ? -1 : npc.getId();
        }
    }

    private static float progress() {
        if (action == null) {
            return 1.0F;
        }
        long elapsed = System.currentTimeMillis() - startMs;
        if (elapsed >= DURATION_MS) {
            action = null;
            targetEntityId = -1;
            return 1.0F;
        }
        return elapsed / (float) DURATION_MS;
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        if (action == null || event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        float t = progress();
        if (action == null || t >= 1.0F) {
            return;
        }
        float reach = t < 0.4F
                ? smooth(t / 0.4F)
                : t < 0.72F ? 1.0F : smooth(1.0F - (t - 0.72F) / 0.28F);

        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        AiNpcEntity npc = resolveTarget(minecraft);
        if (player == null || npc == null) {
            applyFallback(event.getPoseStack(), action, reach);
            return;
        }

        Vec3 aim = aimPoint(npc, action);
        Vec3 local = toViewLocal(player, aim, event.getPartialTick());
        applyAimed(event.getPoseStack(), action, reach, local);
    }

    @Nullable
    private static AiNpcEntity resolveTarget(Minecraft minecraft) {
        if (minecraft.level == null) {
            return null;
        }
        if (targetEntityId >= 0
                && minecraft.level.getEntity(targetEntityId) instanceof AiNpcEntity npc) {
            return npc;
        }
        return DialogueCloseup.focusedNpc();
    }

    /** World-space point on the companion the hand should meet. */
    private static Vec3 aimPoint(AiNpcEntity npc, String kind) {
        double x = npc.getX();
        double z = npc.getZ();
        double y = npc.getY();
        float h = npc.getBbHeight();
        float w = npc.getBbWidth();
        return switch (kind) {
            case NpcInteractions.PAT_HEAD -> new Vec3(x, y + h * 0.98D, z);
            case NpcInteractions.TOUCH_FACE -> new Vec3(x, y + h * 0.88D, z);
            case NpcInteractions.HOLD_HAND -> {
                // Slightly to her right from the player's view — toward her near hand.
                float yaw = npc.getYRot() * Mth.DEG_TO_RAD;
                double sideX = -Mth.cos(yaw) * w * 0.55D;
                double sideZ = -Mth.sin(yaw) * w * 0.55D;
                yield new Vec3(x + sideX, y + h * 0.48D, z + sideZ);
            }
            default -> new Vec3(x, y + h * 0.7D, z);
        };
    }

    /**
     * Eye-space offset: +X right, +Y up, -Z forward (Minecraft camera convention).
     */
    private static Vec3 toViewLocal(LocalPlayer player, Vec3 worldTarget, float partialTick) {
        Vec3 eye = player.getEyePosition(partialTick);
        Vec3 delta = worldTarget.subtract(eye);
        float yaw = player.getViewYRot(partialTick) * Mth.DEG_TO_RAD;
        float pitch = player.getViewXRot(partialTick) * Mth.DEG_TO_RAD;

        double cosYaw = Math.cos(yaw);
        double sinYaw = Math.sin(yaw);
        double x = delta.x * cosYaw + delta.z * sinYaw;
        double z = -delta.x * sinYaw + delta.z * cosYaw;

        double cosPitch = Math.cos(pitch);
        double sinPitch = Math.sin(pitch);
        double y = delta.y * cosPitch - z * sinPitch;
        double z2 = delta.y * sinPitch + z * cosPitch;
        // Camera looks down -Z; keep forward as negative Z for arm reach.
        return new Vec3(x, y, -z2);
    }

    private static void applyAimed(PoseStack pose, String kind, float reach, Vec3 local) {
        // Map world reach into FP hand offsets. Clamp so the arm stays on-screen.
        float forward = Mth.clamp((float) (-local.z), 0.35F, 1.15F);
        float up = Mth.clamp((float) local.y, -0.15F, 0.85F);
        float side = Mth.clamp((float) local.x, -0.55F, 0.35F);

        // FP hand starts bottom-right; pull toward screen center / target.
        float tx = (-0.25F + side * 0.35F) * reach;
        float ty;
        float tz = (-0.15F - forward * 0.55F) * reach;
        float pitch;
        float yaw;
        float roll;
        float wobble = Mth.sin((System.currentTimeMillis() % 1000L) / 1000.0F * Mth.TWO_PI) * 0.03F * reach;

        switch (kind) {
            case NpcInteractions.PAT_HEAD -> {
                ty = (0.12F + up * 0.55F) * reach + wobble;
                pitch = -100.0F - up * 25.0F;
                yaw = -25.0F + side * 20.0F;
                roll = -18.0F;
                // Flatten palm onto crown.
                pose.translate(tx, ty, tz);
                pose.mulPose(Axis.XP.rotationDegrees(pitch * reach));
                pose.mulPose(Axis.YP.rotationDegrees(yaw * reach));
                pose.mulPose(Axis.ZP.rotationDegrees(roll * reach));
            }
            case NpcInteractions.TOUCH_FACE -> {
                ty = (0.06F + up * 0.48F) * reach + wobble * 0.6F;
                pitch = -78.0F - up * 18.0F;
                yaw = -10.0F + side * 25.0F;
                roll = -10.0F;
                pose.translate(tx * 0.9F, ty, tz * 1.05F);
                pose.mulPose(Axis.XP.rotationDegrees(pitch * reach));
                pose.mulPose(Axis.YP.rotationDegrees(yaw * reach));
                pose.mulPose(Axis.ZP.rotationDegrees(roll * reach));
            }
            case NpcInteractions.HOLD_HAND -> {
                ty = (-0.08F + up * 0.35F) * reach;
                pitch = -48.0F - up * 12.0F;
                yaw = -35.0F + side * 15.0F;
                roll = 8.0F;
                pose.translate(tx * 1.1F, ty, tz * 1.15F);
                pose.mulPose(Axis.XP.rotationDegrees(pitch * reach));
                pose.mulPose(Axis.YP.rotationDegrees(yaw * reach));
                pose.mulPose(Axis.ZP.rotationDegrees(roll * reach));
            }
            default -> applyFallback(pose, kind, reach);
        }
    }

    private static void applyFallback(PoseStack pose, String kind, float reach) {
        float wobble = Mth.sin((System.currentTimeMillis() % 1000L) / 1000.0F * Mth.TWO_PI) * 0.04F * reach;
        switch (kind) {
            case NpcInteractions.PAT_HEAD -> {
                pose.translate(-0.2F * reach, 0.42F * reach + wobble, -0.7F * reach);
                pose.mulPose(Axis.XP.rotationDegrees(-105.0F * reach));
                pose.mulPose(Axis.YP.rotationDegrees(-22.0F * reach));
                pose.mulPose(Axis.ZP.rotationDegrees(-16.0F * reach));
            }
            case NpcInteractions.HOLD_HAND -> {
                pose.translate(-0.28F * reach, 0.05F * reach, -0.85F * reach);
                pose.mulPose(Axis.XP.rotationDegrees(-52.0F * reach));
                pose.mulPose(Axis.YP.rotationDegrees(-30.0F * reach));
            }
            case NpcInteractions.TOUCH_FACE -> {
                pose.translate(-0.18F * reach, 0.28F * reach + wobble * 0.5F, -0.78F * reach);
                pose.mulPose(Axis.XP.rotationDegrees(-82.0F * reach));
                pose.mulPose(Axis.YP.rotationDegrees(-12.0F * reach));
            }
            default -> {
            }
        }
    }

    private static float smooth(float x) {
        x = Mth.clamp(x, 0.0F, 1.0F);
        return x * x * (3.0F - 2.0F * x);
    }

    private FirstPersonTouch() {
    }
}
