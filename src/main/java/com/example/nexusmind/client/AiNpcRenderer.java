package com.example.nexusmind.client;

import com.example.nexusmind.entity.AiNpcEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.network.chat.Component;
import org.joml.Matrix4f;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * Renders the NPC model, plus its current line above its head.
 *
 * The line is drawn through vanilla's EntityRenderer.renderNameTag. GeckoLib
 * overrides EntityRenderer.render() without calling super(), so that path is never
 * reached for GeckoLib entities - calling it explicitly is what makes our text
 * appear at all.
 *
 * NOTE: an earlier attempt moved this into a RenderLevelStageEvent pass. That
 * silently stopped rendering entirely; this path is the one verified to work.
 */
public class AiNpcRenderer extends GeoEntityRenderer<AiNpcEntity> {

    /** Extra lift so the bubble sits above the nametag line instead of on top of it. */
    private static final float EXTRA_LIFT = 0.42F;

    /** renderNameTag does not wrap, so keep the line short. */
    private static final int MAX_TAG_LENGTH = 22;

    public AiNpcRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new AiNpcModel());
        this.withScale(1.0F);
    }

    @Override
    public void render(AiNpcEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {

        // Dialogue close-up: enlarge the focused companion locally (camera FOV also zooms).
        boolean closeup = DialogueCloseup.focuses(entity);
        if (closeup) {
            float scale = DialogueCloseup.focusScale();
            poseStack.pushPose();
            poseStack.translate(0.0F, 1.0F, 0.0F);
            poseStack.scale(scale, scale, scale);
            poseStack.translate(0.0F, -1.0F, 0.0F);
        }

        // defaultRender() -> actuallyRender() mutates the pose stack without a
        // guaranteed balanced push/pop, so snapshot and restore the local transform
        // before drawing anything in entity-local space.
        Matrix4f cleanPose = new Matrix4f(poseStack.last().pose());

        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);

        poseStack.last().pose().set(cleanPose);

        String speech = entity.getSpeech();
        boolean hasSpeech = speech != null && !speech.isEmpty();
        if (hasSpeech || entity.isThinking()) {
            Component bubble = Component.literal(truncate(hasSpeech ? speech : "..."))
                    .withStyle(ChatFormatting.AQUA);
            poseStack.pushPose();
            poseStack.translate(0.0F, EXTRA_LIFT, 0.0F);
            this.renderNameTag(entity, bubble, poseStack, bufferSource, packedLight, partialTick);
            poseStack.popPose();
        }

        if (closeup) {
            poseStack.popPose();
        }
    }

    private static String truncate(String text) {
        String single = text.replace('\n', ' ').trim();
        return single.length() <= MAX_TAG_LENGTH
                ? single
                : single.substring(0, MAX_TAG_LENGTH) + "…";
    }
}
