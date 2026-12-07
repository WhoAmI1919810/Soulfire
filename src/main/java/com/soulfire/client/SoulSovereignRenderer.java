package com.soulfire.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.soulfire.SoulfireMod;
import com.soulfire.entity.SoulSovereignEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Renders The Soul Sovereign (泣魂执火者) using the exact blueprint 512x512 translucent-capable atlas,
 * plus live Mirror Soul Burst pure-sensory cyan tether line connecting the target's orbiting Soul Burn
 * particles straight to the Boss's blazing chest core!
 */
public class SoulSovereignRenderer extends MobRenderer<SoulSovereignEntity, SoulSovereignModel> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "textures/entity/soul_sovereign.png");
    private static final ResourceLocation BEAM_TEX =
            ResourceLocation.withDefaultNamespace("textures/entity/beacon_beam.png");

    public SoulSovereignRenderer(EntityRendererProvider.Context context) {
        super(context, new SoulSovereignModel(context.bakeLayer(SoulSovereignModel.LAYER_LOCATION)), 0.85F);
    }

    @Override
    protected int getBlockLightLevel(SoulSovereignEntity entity, BlockPos pos) {
        return 15;
    }

    @Override
    public ResourceLocation getTextureLocation(SoulSovereignEntity entity) {
        return TEXTURE;
    }

    @Nullable
    @Override
    protected RenderType getRenderType(SoulSovereignEntity entity, boolean bodyVisible, boolean translucent, boolean glowing) {
        if (!bodyVisible) return null;
        return RenderType.entityTranslucent(TEXTURE);
    }

    @Override
    public void render(SoulSovereignEntity entity, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, LightTexture.FULL_BRIGHT);

        // Exposed 6.5s vulnerability window: blazing white-cyan pulsing core aura for instant 360° state readability!
        float exposed = entity.getExposedBlend(partialTicks);
        if (exposed > 0.15F) {
            renderExposedCoreAura(entity, exposed, partialTicks, poseStack, buffer);
        }

        // Live Mirror Soul Burst pure-sensory cyan tether line & chest resonance halo
        if (entity.getAction() == SoulSovereignEntity.ACTION_MIRROR_CAST) {
            int targetId = entity.getMirrorTargetId();
            Entity target = targetId >= 0 ? entity.level().getEntity(targetId) : null;
            if (target != null && target.isAlive()) {
                renderMirrorTether(entity, target, partialTicks, poseStack, buffer);
            }
        }
    }

    private void renderExposedCoreAura(SoulSovereignEntity boss, float exposed, float partialTicks,
                                       PoseStack poseStack, MultiBufferSource buffer) {
        float time = boss.tickCount + partialTicks;
        float pulse = 0.88F + Mth.sin(time * 0.45F) * 0.18F;
        poseStack.pushPose();
        poseStack.translate(0.0, 1.32, 0.0);

        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(BEAM_TEX));
        PoseStack.Pose pose = poseStack.last();
        int segs = 20;
        int alpha = (int) (185.0F * exposed);
        float rOuter = 0.92F * pulse;
        float rInner = 0.74F * pulse;
        for (int i = 0; i < segs; i++) {
            float a0 = -time * 0.12F + (float) (i * Math.PI * 2.0 / segs);
            float a1 = -time * 0.12F + (float) ((i + 1) * Math.PI * 2.0 / segs);
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            vc.addVertex(pose, c0 * rInner, 0.0F, s0 * rInner).setColor(73, 240, 255, alpha / 3)
                    .setUv(0, time * 0.08F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, c1 * rInner, 0.0F, s1 * rInner).setColor(73, 240, 255, alpha / 3)
                    .setUv(1, time * 0.08F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, c1 * rOuter, 0.0F, s1 * rOuter).setColor(225, 255, 255, alpha)
                    .setUv(1, time * 0.08F + 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, c0 * rOuter, 0.0F, s0 * rOuter).setColor(225, 255, 255, alpha)
                    .setUv(0, time * 0.08F + 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        }

        poseStack.popPose();
    }

    private void renderMirrorTether(SoulSovereignEntity boss, Entity target, float partialTicks,
                                    PoseStack poseStack, MultiBufferSource buffer) {
        Vec3 from = boss.getPosition(partialTicks).add(0.0, 1.65, 0.0);
        Vec3 to = target.getPosition(partialTicks).add(0.0, target.getBbHeight() * 0.55, 0.0);
        Vec3 delta = to.subtract(from);

        float time = boss.tickCount + partialTicks;
        float charge = Mth.clamp(boss.getActionTicks() / 30.0F, 0.0F, 1.0F);

        poseStack.pushPose();
        poseStack.translate(0.0, 1.65, 0.0);

        // Pass 1: Pulsing cyan resonance halo around Boss chest
        VertexConsumer emissive = buffer.getBuffer(RenderType.entityTranslucentEmissive(BEAM_TEX));
        PoseStack.Pose pose = poseStack.last();
        float haloR = Mth.lerp(charge, 0.55F, 1.35F);
        int haloA = (int) Mth.lerp(charge, 140.0F, 235.0F);
        int segs = 20;
        for (int i = 0; i < segs; i++) {
            float a0 = time * 0.14F + (float) (i * Math.PI * 2.0 / segs);
            float a1 = time * 0.14F + (float) ((i + 1) * Math.PI * 2.0 / segs);
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            emissive.addVertex(pose, c0 * (haloR - 0.12F), 0.0F, s0 * (haloR - 0.12F))
                    .setColor(184, 75, 255, haloA / 2).setUv(0, -time * 0.08F)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            emissive.addVertex(pose, c1 * (haloR - 0.12F), 0.0F, s1 * (haloR - 0.12F))
                    .setColor(184, 75, 255, haloA / 2).setUv(1, -time * 0.08F)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            emissive.addVertex(pose, c1 * haloR, 0.0F, s1 * haloR)
                    .setColor(73, 240, 255, haloA).setUv(1, -time * 0.08F + 0.5F)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            emissive.addVertex(pose, c0 * haloR, 0.0F, s0 * haloR)
                    .setColor(73, 240, 255, haloA).setUv(0, -time * 0.08F + 0.5F)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        }

        // Pass 2: Fine crackling electric-cyan Soul Tether line from player directly into Boss chest core!
        VertexConsumer lineVc = buffer.getBuffer(RenderType.lightning());
        int steps = 10;
        Vec3 dir = delta.lengthSqr() > 1e-4 ? delta.normalize() : new Vec3(0, 0, 1);
        Vec3 side = Math.abs(dir.y) < 0.9 ? dir.cross(new Vec3(0, 1, 0)).normalize() : new Vec3(1, 0, 0);
        Vec3 up = side.cross(dir).normalize();
        float w = Mth.lerp(charge, 0.045F, 0.095F);
        int alpha = (int) Mth.lerp(charge, 170.0F, 245.0F);

        Vec3 prev = Vec3.ZERO;
        for (int i = 1; i <= steps; i++) {
            float u = (float) i / steps;
            float wave = Mth.sin(u * Mth.PI);
            float sway = Mth.sin(time * 0.45F + u * 8.0F) * 0.16F * wave;
            float lift = Mth.cos(time * 0.35F + u * 6.0F) * 0.12F * wave;
            Vec3 next = delta.scale(u).add(side.scale(sway)).add(up.scale(lift));
            drawRibbon(pose, lineVc, prev, next, side.scale(w), 73, 240, 255, 214, 255, 255, alpha);
            drawRibbon(pose, lineVc, prev, next, up.scale(w), 73, 240, 255, 214, 255, 255, alpha);
            prev = next;
        }

        poseStack.popPose();
    }

    private static void drawRibbon(PoseStack.Pose pose, VertexConsumer vc, Vec3 a, Vec3 b, Vec3 off,
                                   int r0, int g0, int b0, int r1, int g1, int b1, int alpha) {
        vc.addVertex(pose, (float) (a.x - off.x), (float) (a.y - off.y), (float) (a.z - off.z)).setColor(r0, g0, b0, alpha);
        vc.addVertex(pose, (float) (a.x + off.x), (float) (a.y + off.y), (float) (a.z + off.z)).setColor(r0, g0, b0, alpha);
        vc.addVertex(pose, (float) (b.x + off.x), (float) (b.y + off.y), (float) (b.z + off.z)).setColor(r1, g1, b1, alpha);
        vc.addVertex(pose, (float) (b.x - off.x), (float) (b.y - off.y), (float) (b.z - off.z)).setColor(r1, g1, b1, alpha);

        vc.addVertex(pose, (float) (b.x - off.x), (float) (b.y - off.y), (float) (b.z - off.z)).setColor(r1, g1, b1, alpha);
        vc.addVertex(pose, (float) (b.x + off.x), (float) (b.y + off.y), (float) (b.z + off.z)).setColor(r1, g1, b1, alpha);
        vc.addVertex(pose, (float) (a.x + off.x), (float) (a.y + off.y), (float) (a.z + off.z)).setColor(r0, g0, b0, alpha);
        vc.addVertex(pose, (float) (a.x - off.x), (float) (a.y - off.y), (float) (a.z - off.z)).setColor(r0, g0, b0, alpha);
    }
}
