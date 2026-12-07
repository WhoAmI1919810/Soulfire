package com.soulfire.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.soulfire.SoulfireMod;
import com.soulfire.entity.DarkSoulCoreEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Renders Dark Soul Core (暗魂核): hostile ~10x12x10 px floating dark crying-obsidian lantern
 * burning with deep purple-magenta (#B84BFF / #E63E86) — strictly distinct from player's cyan lantern!
 */
public class DarkSoulCoreRenderer extends EntityRenderer<DarkSoulCoreEntity> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "textures/entity/dark_soul_core.png");
    private static final ResourceLocation BEAM_TEX =
            ResourceLocation.withDefaultNamespace("textures/entity/beacon_beam.png");

    public DarkSoulCoreRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.32F;
    }

    @Override
    public ResourceLocation getTextureLocation(DarkSoulCoreEntity entity) {
        return TEXTURE;
    }

    @Override
    public void render(DarkSoulCoreEntity entity, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        float time = entity.tickCount + partialTicks;
        float bob = Mth.sin(time * 0.16F) * 0.08F;

        poseStack.pushPose();
        poseStack.translate(0.0, 0.12 + bob, 0.0);

        // 1. Dark Crying-Obsidian + Magenta-Violet 3D Mini-Lantern Cage (~10x12x10 px)
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(time * 3.2F));
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        PoseStack.Pose pose = poseStack.last();

        float hw = 5.0F / 16.0F;
        float hBody = 9.0F / 16.0F;
        drawBox(pose, vc, -hw, 0.0F, -hw, hw, hBody, hw,
                0.0F, 0.0F, 10.0F / 32.0F, 9.0F / 32.0F,
                0.0F, 9.0F / 32.0F, 10.0F / 32.0F, 19.0F / 32.0F);

        float hwCap = 3.0F / 16.0F;
        float hCap = 3.0F / 16.0F;
        drawBox(pose, vc, -hwCap, hBody, -hwCap, hwCap, hBody + hCap, hwCap,
                10.0F / 32.0F, 0.0F, 16.0F / 32.0F, 3.0F / 32.0F,
                10.0F / 32.0F, 3.0F / 32.0F, 16.0F / 32.0F, 9.0F / 32.0F);
        poseStack.popPose();

        // 2. Hostile Dark-Purple / Magenta Orbit Ring (#B84BFF -> #E63E86)
        VertexConsumer ringVc = buffer.getBuffer(RenderType.entityTranslucentEmissive(BEAM_TEX));
        PoseStack.Pose rPose = poseStack.last();
        float rOuter = 0.56F;
        float rInner = 0.48F;
        float ry = 0.30F;
        int segs = 16;
        for (int i = 0; i < segs; i++) {
            float a0 = -time * 0.1F + (float) (i * Math.PI * 2.0 / segs);
            float a1 = -time * 0.1F + (float) ((i + 1) * Math.PI * 2.0 / segs);
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            ringVc.addVertex(rPose, c0 * rInner, ry, s0 * rInner).setColor(109, 34, 199, 95)
                    .setUv(0, time * 0.05F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(rPose, 0, 1, 0);
            ringVc.addVertex(rPose, c1 * rInner, ry, s1 * rInner).setColor(109, 34, 199, 95)
                    .setUv(1, time * 0.05F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(rPose, 0, 1, 0);
            ringVc.addVertex(rPose, c1 * rOuter, ry, s1 * rOuter).setColor(230, 62, 134, 215)
                    .setUv(1, time * 0.05F + 0.4F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(rPose, 0, 1, 0);
            ringVc.addVertex(rPose, c0 * rOuter, ry, s0 * rOuter).setColor(230, 62, 134, 215)
                    .setUv(0, time * 0.05F + 0.4F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(rPose, 0, 1, 0);
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    private static void drawBox(PoseStack.Pose pose, VertexConsumer vc,
                                float x0, float y0, float z0, float x1, float y1, float z1,
                                float su0, float sv0, float su1, float sv1,
                                float cu0, float cv0, float cu1, float cv1) {
        quad(pose, vc, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, su0, sv1, su1, sv0, 0, 0, -1);
        quad(pose, vc, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, su0, sv1, su1, sv0, 0, 0, 1);
        quad(pose, vc, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, su0, sv1, su1, sv0, -1, 0, 0);
        quad(pose, vc, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, su0, sv1, su1, sv0, 1, 0, 0);
        quad(pose, vc, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, cu0, cv1, cu1, cv0, 0, 1, 0);
        quad(pose, vc, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, cu0, cv1, cu1, cv0, 0, -1, 0);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer vc,
                             float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3,
                             float u0, float vBot, float u1, float vTop,
                             float nx, float ny, float nz) {
        vc.addVertex(pose, x0, y0, z0).setColor(255, 255, 255, 255).setUv(u0, vBot).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x1, y1, z1).setColor(255, 255, 255, 255).setUv(u1, vBot).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x2, y2, z2).setColor(255, 255, 255, 255).setUv(u1, vTop).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x3, y3, z3).setColor(255, 255, 255, 255).setUv(u0, vTop).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, nx, ny, nz);
    }
}
