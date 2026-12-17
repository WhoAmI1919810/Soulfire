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
    private static final ResourceLocation GLOW_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "textures/entity/sovereign_lantern_glow.png");
    private static final ResourceLocation BEAM_TEX =
            ResourceLocation.withDefaultNamespace("textures/entity/beacon_beam.png");

    public SovereignLanternRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.65F;
    }

    /** Crying-obsidian boss cage: rune-channelled 3x3 posts, three-step crown and a forged carry ring. */
    private static void cage(LanternMesh cage) {
        cage.box(-10, 0, -10, 20, 2, 20, 0, 0, 0, 2);
        cage.box(-10, 18, -10, 20, 2, 20, 0, 0, 0, 2);
        for (int x = -10; x <= 7; x += 17) {
            for (int z = -10; z <= 7; z += 17) {
                cage.box(x, 2, z, 3, 16, 3, 20, 0, 20, 16);
            }
        }
        cage.box(-8, 20, -8, 16, 2, 16, 24, 0, 24, 2);
        cage.box(-6, 22, -6, 12, 3, 12, 0, 23, 0, 26);
        cage.box(-4, 25, -4, 8, 1, 8, 12, 23, 12, 24);
        cage.box(-5, 26, -1, 2, 3, 2, 0, 40, 2, 40);
        cage.box(3, 26, -1, 2, 3, 2, 0, 40, 2, 40);
        cage.box(-5, 29, -1, 10, 2, 2, 0, 44, 0, 46);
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

        // 1. Giant 20x31x20 px crying-obsidian boss cage with a glowing rune pass, then the emissive core
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(time * (1.2F + prog * 4.5F)));
        poseStack.scale(1 / 16F, 1 / 16F, 1 / 16F);
        cage(new LanternMesh(poseStack.last(), buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), 64, packedLight));
        cage(new LanternMesh(poseStack.last(), buffer.getBuffer(RenderType.eyes(GLOW_TEXTURE)), 64, LightTexture.FULL_BRIGHT));
        poseStack.translate(0, 10, 0);
        poseStack.scale(pulse, pulse, pulse);
        LanternMesh core = new LanternMesh(poseStack.last(), buffer.getBuffer(RenderType.entityTranslucentEmissive(TEXTURE)),
                64, LightTexture.FULL_BRIGHT);
        core.box(-6, -6, -6, 12, 12, 12, 20, 20, 20, 20);
        core.flame(-8, 0, 0, 0);
        core.flame(0, 0, 8, 0);
        core.flame(0, -8, 0, 0);
        core.flame(0, 0, 0, 8);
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
}
