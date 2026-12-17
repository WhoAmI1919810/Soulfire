package com.soulfire.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.soulfire.SoulfireMod;
import com.soulfire.entity.SoulEmberEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * Fullbright camera-facing glowing billboard sprite for SoulEmberEntity (余魂微粒).
 */
public class SoulEmberRenderer extends EntityRenderer<SoulEmberEntity> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "textures/entity/soul_ember.png");

    public SoulEmberRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(SoulEmberEntity entity) {
        return TEXTURE;
    }

    @Override
    public void render(SoulEmberEntity entity, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        float fade = entity.getFadeAlpha(partialTicks);
        if (fade <= 0.01F) return;

        poseStack.pushPose();
        float basePulse = 0.28F + 0.06F * (float) Math.sin((entity.tickCount + partialTicks) * 0.25F);
        float pulse = basePulse * (0.25F + 0.75F * fade);
        poseStack.translate(0.0, 0.18, 0.0);
        poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());
        poseStack.scale(pulse, pulse, pulse);

        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(TEXTURE));
        PoseStack.Pose pose = poseStack.last();
        int alpha = Math.max(4, Math.round(240.0F * fade));

        vc.addVertex(pose, -1.0F, -1.0F, 0.0F).setColor(255, 255, 255, alpha).setUv(0.0F, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(pose, 1.0F, -1.0F, 0.0F).setColor(255, 255, 255, alpha).setUv(1.0F, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(pose, 1.0F, 1.0F, 0.0F).setColor(255, 255, 255, alpha).setUv(1.0F, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(pose, -1.0F, 1.0F, 0.0F).setColor(255, 255, 255, alpha).setUv(0.0F, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);

        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }
}
