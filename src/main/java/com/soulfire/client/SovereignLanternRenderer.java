package com.soulfire.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.soulfire.SoulfireMod;
import com.soulfire.entity.SovereignLanternEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Renders the Giant Sovereign Lantern (巨型紫灯 · ~20x28x20 px):
 * Dark crying-obsidian frame with bone ribs & ominous dark-purple/magenta (#B84BFF / #E63E86) core
 * plus dual expanding shockwave charge rings intensifying across its 5.0-second countdown!
 */
public class SovereignLanternRenderer extends EntityRenderer<SovereignLanternEntity> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "textures/entity/sovereign_lantern.png");
    private static final ResourceLocation BEAM_TEX =
            ResourceLocation.withDefaultNamespace("textures/entity/beacon_beam.png");

    public SovereignLanternRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.65F;
    }

    @Override
    public ResourceLocation getTextureLocation(SovereignLanternEntity entity) {
        return TEXTURE;
    }

    @Override
    public void render(SovereignLanternEntity entity, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        float time = entity.tickCount + partialTicks;
        float prog = entity.getChargeProgress();
        float pulse = 1.0F + prog * 0.14F + Mth.sin(time * (0.25F + prog * 0.75F)) * (0.03F + prog * 0.06F);
        float bob = Mth.sin(time * 0.12F) * 0.09F;

        poseStack.pushPose();
        poseStack.translate(0.0, 0.08 + bob, 0.0);

        // 1. Giant 20x28x20 px Crying-Obsidian + Purple-Magenta Boss Lantern Cage
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(time * (1.2F + prog * 4.5F)));
        poseStack.scale(pulse, pulse, pulse);

        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        PoseStack.Pose pose = poseStack.last();

        float hw = 10.0F / 16.0F;
        float hBody = 20.0F / 16.0F;
        drawBox(pose, vc, -hw, 0.0F, -hw, hw, hBody, hw,
                0.0F, 0.0F, 20.0F / 64.0F, 20.0F / 64.0F,
                0.0F, 20.0F / 64.0F, 20.0F / 64.0F, 40.0F / 64.0F);

        // Ornate upper crown hood (14x5x14 px)
        float hwHood = 7.0F / 16.0F;
        float hHood = 5.0F / 16.0F;
        drawBox(pose, vc, -hwHood, hBody, -hwHood, hwHood, hBody + hHood, hwHood,
                20.0F / 64.0F, 0.0F, 34.0F / 64.0F, 5.0F / 64.0F,
                20.0F / 64.0F, 5.0F / 64.0F, 34.0F / 64.0F, 19.0F / 64.0F);

        // Top iron-obsidian bail ring (10x4x2 px)
        float hwBail = 5.0F / 16.0F;
        float hBail = 3.0F / 16.0F;
        drawBox(pose, vc, -hwBail, hBody + hHood, -0.07F, hwBail, hBody + hHood + hBail, 0.07F,
                34.0F / 64.0F, 0.0F, 44.0F / 64.0F, 3.0F / 64.0F,
                34.0F / 64.0F, 3.0F / 64.0F, 44.0F / 64.0F, 5.0F / 64.0F);

        poseStack.popPose();

        // 2. Dual Expanding Magenta-Violet Charge Warning Rings (matching 03A!)
        VertexConsumer ringVc = buffer.getBuffer(RenderType.entityTranslucentEmissive(BEAM_TEX));
        PoseStack.Pose rPose = poseStack.last();
        int alpha = (int) Mth.lerp(prog, 135.0F, 240.0F);

        // Primary horizontal charging ring expanding from 0.95m -> 2.35m
        float r1 = Mth.lerp(prog, 0.95F, 2.35F);
        drawRing(rPose, ringVc, 0.72F, r1 - 0.14F, r1, 24, 109, 34, 199, 230, 62, 134, alpha, -time * 0.08F);

        // Secondary tilted countdown ring
        poseStack.pushPose();
        poseStack.translate(0.0, 0.72, 0.0);
        poseStack.mulPose(Axis.XP.rotationDegrees(22.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(-time * (2.5F + prog * 6.0F)));
        float r2 = Mth.lerp(prog, 1.05F, 2.05F);
        drawRing(poseStack.last(), ringVc, 0.0F, r2 - 0.11F, r2, 24, 184, 75, 255, 245, 214, 255, (int) (alpha * 0.85F), time * 0.1F);
        poseStack.popPose();

        // Ground warning pulse ring (1.4m -> 4.2m cyclic radar so players know to take cover behind a pillar!)
        float radarT = (time * 0.05F * (1.0F + prog)) % 1.0F;
        float radarR = Mth.lerp(radarT, 0.9F, 4.5F);
        int radarA = (int) ((1.0F - radarT) * Mth.lerp(prog, 130.0F, 230.0F));
        drawRing(rPose, ringVc, 0.05F, Math.max(0.1F, radarR - 0.22F), radarR, 28,
                184, 75, 255, 230, 62, 134, radarA, radarT);

        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    private static void drawRing(PoseStack.Pose pose, VertexConsumer vc, float y, float innerR, float outerR,
                                 int segs, int ir, int ig, int ib, int or, int og, int ob, int alpha, float vOff) {
        if (alpha <= 4) return;
        for (int i = 0; i < segs; i++) {
            float a0 = (float) (i * Math.PI * 2.0 / segs);
            float a1 = (float) ((i + 1) * Math.PI * 2.0 / segs);
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            vc.addVertex(pose, c0 * innerR, y, s0 * innerR).setColor(ir, ig, ib, alpha / 3)
                    .setUv(0, vOff).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, c1 * innerR, y, s1 * innerR).setColor(ir, ig, ib, alpha / 3)
                    .setUv(1, vOff).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, c1 * outerR, y, s1 * outerR).setColor(or, og, ob, alpha)
                    .setUv(1, vOff + 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, c0 * outerR, y, s0 * outerR).setColor(or, og, ob, alpha)
                    .setUv(0, vOff + 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        }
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
