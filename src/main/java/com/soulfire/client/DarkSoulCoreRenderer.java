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
    private static final ResourceLocation GLOW_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "textures/entity/dark_soul_core_glow.png");
    private static final ResourceLocation BEAM_TEX =
            ResourceLocation.withDefaultNamespace("textures/entity/beacon_beam.png");

    public DarkSoulCoreRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.32F;
    }

    /** Carved crying-obsidian cage: rune-cut corner posts between two plates, stepped cap and finial. */
    private static void cage(LanternMesh cage) {
        cage.box(-5, 0, -5, 10, 1, 10, 0, 0, 0, 1);
        cage.box(-5, 8, -5, 10, 1, 10, 0, 0, 0, 1);
        for (int x = -5; x <= 3; x += 8) {
            for (int z = -5; z <= 3; z += 8) {
                cage.box(x, 1, z, 2, 7, 2, 10, 0, 10, 7);
            }
        }
        cage.box(-4, 9, -4, 8, 1, 8, 12, 0, 12, 1);
        cage.box(-3, 10, -3, 6, 2, 6, 0, 11, 0, 13);
        cage.box(-1, 12, -1, 2, 2, 2, 6, 11, 6, 13);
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

        // 1. Carved crying-obsidian cage (10x14x10 px) with a glowing rune pass, then the emissive core
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(time * 3.2F));
        poseStack.scale(1 / 16F, 1 / 16F, 1 / 16F);
        cage(new LanternMesh(poseStack.last(), buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), 32, packedLight));
        cage(new LanternMesh(poseStack.last(), buffer.getBuffer(RenderType.eyes(GLOW_TEXTURE)), 32, LightTexture.FULL_BRIGHT));
        poseStack.translate(0, 4.5, 0);
        float pulse = 1F + Mth.sin(time * 0.22F) * 0.04F;
        poseStack.scale(pulse, pulse, pulse);
        LanternMesh core = new LanternMesh(poseStack.last(), buffer.getBuffer(RenderType.entityTranslucentEmissive(TEXTURE)),
                32, LightTexture.FULL_BRIGHT);
        core.box(-3, -3, -3, 6, 6, 6, 20, 0, 20, 0);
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
}
