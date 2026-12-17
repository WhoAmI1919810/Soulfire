package com.soulfire.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.soulfire.SoulfireMod;
import com.soulfire.entity.SoulLanternEntity;
import com.soulfire.item.SoulLanternItem;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Renders the deployed floating 3D Soul-Catching Lantern Entity (实体态招魂提灯):
 * - Hovering forged-iron & cyan-flame 3D lantern cage (exact 1:1 pixel density)
 * - Orbiting translucent cyan-violet energy halo scaled by remaining charges
 * - 1..4 orbiting luminous Soul Ember pips visually showing remaining volleys (1 pip = 4 charges)
 */
public class SoulLanternEntityRenderer extends EntityRenderer<SoulLanternEntity> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "textures/entity/soul_lantern_entity.png");
    private static final ResourceLocation BEAM_TEX =
            ResourceLocation.withDefaultNamespace("textures/entity/beacon_beam.png");

    public SoulLanternEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.28F;
    }

    @Override
    public ResourceLocation getTextureLocation(SoulLanternEntity entity) {
        return TEXTURE;
    }

    @Override
    public void render(SoulLanternEntity entity, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        float time = entity.tickCount + partialTicks;
        int charges = entity.getCharges();
        float chargeRatio = Mth.clamp((float) charges / SoulLanternItem.MAX_CHARGES, 0.0F, 1.0F);
        float fireRecoil = entity.getFirePulse() > 0 ? (entity.getFirePulse() / 8.0F) : 0.0F;

        float bob = Mth.sin(time * 0.14F) * 0.07F;
        float spinDeg = time * 2.4F + fireRecoil * 35.0F;
        float scaleBoost = 1.0F + fireRecoil * 0.14F;

        poseStack.pushPose();
        poseStack.translate(0.0, 0.14 + bob, 0.0);

        // 1. Floating 3D Lantern Body (full-bright cutout/emissive so the blue flame blazes cleanly!)
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(spinDeg));

        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        PoseStack.Pose pose = poseStack.last();

        // Main 6x7x6 lantern cage (0.375m x 0.4375m x 0.375m), exact 1:1 UV on 16x16 texture!
        float hw = 3.0F / 16.0F;
        float hBody = 7.0F / 16.0F;
        drawTexturedBox(pose, vc, -hw, 0.0F, -hw, hw, hBody, hw,
                0 / 16.0F, 0 / 16.0F, 6 / 16.0F, 7 / 16.0F,     // sides (6x7)
                0 / 16.0F, 7 / 16.0F, 6 / 16.0F, 13 / 16.0F,    // top/bottom cap (6x6)
                LightTexture.FULL_BRIGHT);

        // Upper 4x2x4 forged iron hood
        float hwCap = 2.0F / 16.0F;
        float hCap = 2.0F / 16.0F;
        drawTexturedBox(pose, vc, -hwCap, hBody, -hwCap, hwCap, hBody + hCap, hwCap,
                6 / 16.0F, 0 / 16.0F, 10 / 16.0F, 2 / 16.0F,    // hood sides (4x2)
                6 / 16.0F, 2 / 16.0F, 10 / 16.0F, 6 / 16.0F,    // hood top (4x4)
                LightTexture.FULL_BRIGHT);

        // Crossed top forged iron handle ring (4x3 cutout)
        float hRingY0 = hBody + hCap;
        float hRingY1 = hRingY0 + 3.0F / 16.0F;
        float hwRing = 2.0F / 16.0F;
        float ru0 = 10 / 16.0F, rv0 = 0 / 16.0F, ru1 = 14 / 16.0F, rv1 = 3 / 16.0F;
        drawPlane(pose, vc, -hwRing, hRingY0, 0, hwRing, hRingY1, 0, ru0, rv0, ru1, rv1, LightTexture.FULL_BRIGHT);
        drawPlane(pose, vc, 0, hRingY0, -hwRing, 0, hRingY1, hwRing, ru0, rv0, ru1, rv1, LightTexture.FULL_BRIGHT);

        poseStack.popPose();

        // 2. Orbiting glowing cyan-violet energy ring & charge pips (1 pip = 4 charges = 1 volley!)
        if (charges > 0) {
            VertexConsumer ringVc = buffer.getBuffer(RenderType.entityTranslucentEmissive(BEAM_TEX));
            PoseStack.Pose ringPose = poseStack.last();
            float orbitRadius = 0.44F + fireRecoil * 0.14F;
            float ringR = orbitRadius * scaleBoost;
            float ringY = 0.24F;
            float ringAlpha = 90.0F + 115.0F * chargeRatio;
            int segs = 16;
            float vScroll = -time * 0.06F;
            int innerR = entity.isInfinite() ? 245 : 155;
            int innerG = entity.isInfinite() ? 196 : 66;
            int innerB = entity.isInfinite() ? 92 : 232;
            int outerR = entity.isInfinite() ? 216 : 73;
            int outerG = entity.isInfinite() ? 116 : 240;
            int outerB = 255;
            for (int i = 0; i < segs; i++) {
                float a0 = time * 0.08F + (float) (i * Math.PI * 2.0 / segs);
                float a1 = time * 0.08F + (float) ((i + 1) * Math.PI * 2.0 / segs);
                float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
                float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
                ringVc.addVertex(ringPose, c0 * (ringR - 0.05F), ringY, s0 * (ringR - 0.05F))
                        .setColor(innerR, innerG, innerB, (int) (ringAlpha * 0.55F)).setUv(0, vScroll).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(ringPose, 0, 1, 0);
                ringVc.addVertex(ringPose, c1 * (ringR - 0.05F), ringY, s1 * (ringR - 0.05F))
                        .setColor(innerR, innerG, innerB, (int) (ringAlpha * 0.55F)).setUv(1, vScroll).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(ringPose, 0, 1, 0);
                ringVc.addVertex(ringPose, c1 * ringR, ringY, s1 * ringR)
                        .setColor(outerR, outerG, outerB, (int) ringAlpha).setUv(1, vScroll + 0.4F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(ringPose, 0, 1, 0);
                ringVc.addVertex(ringPose, c0 * ringR, ringY, s0 * ringR)
                        .setColor(outerR, outerG, outerB, (int) ringAlpha).setUv(0, vScroll + 0.4F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(ringPose, 0, 1, 0);
            }

            // Soul Lure (诱魂 I): secondary tilted beckoning halo ring so lure lanterns read immediately at a glance
            if (entity.hasSoulLure()) {
                poseStack.pushPose();
                poseStack.translate(0.0, ringY + 0.08F, 0.0);
                poseStack.mulPose(Axis.YP.rotationDegrees(-time * 3.0F));
                poseStack.mulPose(Axis.XP.rotationDegrees(26.0F));
                PoseStack.Pose lurePose = poseStack.last();
                float lureR = ringR + 0.16F + Mth.sin(time * 0.18F) * 0.03F;
                float lureAlpha = 110.0F + 85.0F * chargeRatio;
                for (int i = 0; i < segs; i++) {
                    float a0 = (float) (i * Math.PI * 2.0 / segs);
                    float a1 = (float) ((i + 1) * Math.PI * 2.0 / segs);
                    float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
                    float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
                    ringVc.addVertex(lurePose, c0 * (lureR - 0.045F), 0.0F, s0 * (lureR - 0.045F))
                            .setColor(186, 98, 255, (int) (lureAlpha * 0.55F)).setUv(0, -vScroll).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(lurePose, 0, 1, 0);
                    ringVc.addVertex(lurePose, c1 * (lureR - 0.045F), 0.0F, s1 * (lureR - 0.045F))
                            .setColor(186, 98, 255, (int) (lureAlpha * 0.55F)).setUv(1, -vScroll).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(lurePose, 0, 1, 0);
                    ringVc.addVertex(lurePose, c1 * lureR, 0.0F, s1 * lureR)
                            .setColor(94, 244, 255, (int) lureAlpha).setUv(1, -vScroll + 0.4F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(lurePose, 0, 1, 0);
                    ringVc.addVertex(lurePose, c0 * lureR, 0.0F, s0 * lureR)
                            .setColor(94, 244, 255, (int) lureAlpha).setUv(0, -vScroll + 0.4F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(lurePose, 0, 1, 0);
                }
                poseStack.popPose();
            }

            // Orbiting luminous diamond pips representing remaining charges (1..4 volleys)
            int pips = Math.max(1, (charges + 3) / 4);
            VertexConsumer addVc = buffer.getBuffer(RenderType.lightning());
            for (int p = 0; p < pips; p++) {
                float ang = -time * 0.14F + (float) (p * Math.PI * 2.0 / pips);
                float px = Mth.cos(ang) * (orbitRadius + 0.04F);
                float pz = Mth.sin(ang) * (orbitRadius + 0.04F);
                float py = ringY + Mth.sin(time * 0.2F + p * 1.6F) * 0.06F;
                float pr = 0.065F;
                for (int k = 0; k < 4; k++) {
                    float ka0 = (float) (k * Math.PI * 0.5);
                    float ka1 = (float) ((k + 1) * Math.PI * 0.5);
                    float kx0 = px + Mth.cos(ka0) * pr, kz0 = pz + Mth.sin(ka0) * pr;
                    float kx1 = px + Mth.cos(ka1) * pr, kz1 = pz + Mth.sin(ka1) * pr;
                    addVc.addVertex(ringPose, kx0, py, kz0).setColor(120, 248, 255, 220);
                    addVc.addVertex(ringPose, kx1, py, kz1).setColor(120, 248, 255, 220);
                    addVc.addVertex(ringPose, px, py + pr * 1.4F, pz).setColor(230, 255, 255, 240);
                    addVc.addVertex(ringPose, px, py + pr * 1.4F, pz).setColor(230, 255, 255, 240);

                    addVc.addVertex(ringPose, kx1, py, kz1).setColor(120, 248, 255, 210);
                    addVc.addVertex(ringPose, kx0, py, kz0).setColor(120, 248, 255, 210);
                    addVc.addVertex(ringPose, px, py - pr * 1.4F, pz).setColor(155, 66, 232, 180);
                    addVc.addVertex(ringPose, px, py - pr * 1.4F, pz).setColor(155, 66, 232, 180);
                }
            }
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    private static void drawTexturedBox(PoseStack.Pose pose, VertexConsumer vc,
                                        float x0, float y0, float z0, float x1, float y1, float z1,
                                        float su0, float sv0, float su1, float sv1,
                                        float cu0, float cv0, float cu1, float cv1, int light) {
        // North (-Z)
        quad(pose, vc, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, su0, sv1, su1, sv0, 0, 0, -1, light);
        // South (+Z)
        quad(pose, vc, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, su0, sv1, su1, sv0, 0, 0, 1, light);
        // West (-X)
        quad(pose, vc, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, su0, sv1, su1, sv0, -1, 0, 0, light);
        // East (+X)
        quad(pose, vc, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, su0, sv1, su1, sv0, 1, 0, 0, light);
        // Up (+Y)
        quad(pose, vc, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, cu0, cv1, cu1, cv0, 0, 1, 0, light);
        // Down (-Y)
        quad(pose, vc, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, cu0, cv1, cu1, cv0, 0, -1, 0, light);
    }

    private static void drawPlane(PoseStack.Pose pose, VertexConsumer vc,
                                  float x0, float y0, float z0, float x1, float y1, float z1,
                                  float u0, float v0, float u1, float v1, int light) {
        quad(pose, vc, x0, y0, z0, x1, y0, z1, x1, y1, z1, x0, y1, z0, u0, v1, u1, v0, 0, 1, 0, light);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer vc,
                             float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3,
                             float u0, float vBot, float u1, float vTop,
                             float nx, float ny, float nz, int light) {
        vc.addVertex(pose, x0, y0, z0).setColor(255, 255, 255, 255).setUv(u0, vBot).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x1, y1, z1).setColor(255, 255, 255, 255).setUv(u1, vBot).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x2, y2, z2).setColor(255, 255, 255, 255).setUv(u1, vTop).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x3, y3, z3).setColor(255, 255, 255, 255).setUv(u0, vTop).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
