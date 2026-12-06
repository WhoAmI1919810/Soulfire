package com.soulfire.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.soulfire.SoulfireMod;
import com.soulfire.entity.SoulBlazeEntity;
import net.minecraft.client.model.BlazeModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Renders Soul Blaze with its cyan flame texture, orbiting cyan energy shield ring,
 * and live Soul Drain beam during SOUL_DRAIN channel!
 */
public class SoulBlazeRenderer extends MobRenderer<SoulBlazeEntity, BlazeModel<SoulBlazeEntity>> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "textures/entity/soul_blaze.png");
    private static final ResourceLocation BEAM_TEX =
            ResourceLocation.withDefaultNamespace("textures/entity/beacon_beam.png");

    public SoulBlazeRenderer(EntityRendererProvider.Context context) {
        super(context, new BlazeModel<>(context.bakeLayer(ModelLayers.BLAZE)), 0.55F);
    }

    @Override
    protected int getBlockLightLevel(SoulBlazeEntity entity, BlockPos pos) {
        return 15;
    }

    @Override
    public ResourceLocation getTextureLocation(SoulBlazeEntity entity) {
        return TEXTURE;
    }

    @Override
    public void render(SoulBlazeEntity entity, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, LightTexture.FULL_BRIGHT);

        // 1. Render glowing cyan-violet Soul Shield orbit ring when shielded
        if (entity.isShieldActive()) {
            renderShieldRing(entity, partialTicks, poseStack, buffer);
        }

        // 2. Render Soul Drain beam when draining a nearby undead entity
        int drainId = entity.getDrainTargetId();
        if (drainId >= 0) {
            Entity target = entity.level().getEntity(drainId);
            if (target != null && target.isAlive()) {
                renderDrainBeam(entity, target, partialTicks, poseStack, buffer);
            }
        }
    }

    private void renderShieldRing(SoulBlazeEntity entity, float partialTicks,
                                  PoseStack poseStack, MultiBufferSource buffer) {
        poseStack.pushPose();
        float time = (entity.tickCount + partialTicks) * 0.12F;
        poseStack.translate(0.0, 1.05, 0.0);
        VertexConsumer vc = buffer.getBuffer(RenderType.beaconBeam(BEAM_TEX, true));
        PoseStack.Pose pose = poseStack.last();

        int segments = 12;
        float radius = 0.92F;
        float halfH = 0.14F;
        for (int i = 0; i < segments; i++) {
            float a0 = time + (float) (i * Math.PI * 2.0 / segments);
            float a1 = time + (float) ((i + 1) * Math.PI * 2.0 / segments);
            float x0 = (float) Math.cos(a0) * radius;
            float z0 = (float) Math.sin(a0) * radius;
            float x1 = (float) Math.cos(a1) * radius;
            float z1 = (float) Math.sin(a1) * radius;
            float vOff = (time * 0.25F) % 1.0F;

            vc.addVertex(pose, x0, -halfH, z0).setColor(73, 240, 255, 165).setUv(0, vOff).setOverlay(0).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
            vc.addVertex(pose, x1, -halfH, z1).setColor(155, 66, 232, 165).setUv(1, vOff).setOverlay(0).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
            vc.addVertex(pose, x1, halfH, z1).setColor(196, 255, 255, 165).setUv(1, vOff + 0.5F).setOverlay(0).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
            vc.addVertex(pose, x0, halfH, z0).setColor(73, 240, 255, 165).setUv(0, vOff + 0.5F).setOverlay(0).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        }
        poseStack.popPose();
    }

    private void renderDrainBeam(SoulBlazeEntity entity, Entity target, float partialTicks,
                                 PoseStack poseStack, MultiBufferSource buffer) {
        Vec3 from = entity.getPosition(partialTicks).add(0, 1.15, 0);
        Vec3 to = target.getPosition(partialTicks).add(0, target.getBbHeight() * 0.5, 0);
        Vec3 delta = to.subtract(from);

        poseStack.pushPose();
        poseStack.translate(0.0, 1.15, 0.0);
        VertexConsumer vc = buffer.getBuffer(RenderType.beaconBeam(BEAM_TEX, true));
        PoseStack.Pose pose = poseStack.last();

        float w = 0.14F;
        float scroll = -((entity.tickCount + partialTicks) * 0.08F);
        float dx = (float) delta.x;
        float dy = (float) delta.y;
        float dz = (float) delta.z;

        // Crossed glowing soul siphon ribbon
        vc.addVertex(pose, -w, 0, 0).setColor(73, 240, 255, 210).setUv(0, scroll).setOverlay(0).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(pose, w, 0, 0).setColor(73, 240, 255, 210).setUv(1, scroll).setOverlay(0).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(pose, dx + w, dy, dz).setColor(155, 66, 232, 210).setUv(1, scroll + 2.0F).setOverlay(0).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(pose, dx - w, dy, dz).setColor(155, 66, 232, 210).setUv(0, scroll + 2.0F).setOverlay(0).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);

        vc.addVertex(pose, 0, -w, 0).setColor(196, 255, 255, 190).setUv(0, scroll).setOverlay(0).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(pose, 0, w, 0).setColor(196, 255, 255, 190).setUv(1, scroll).setOverlay(0).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(pose, dx, dy + w, dz).setColor(155, 66, 232, 190).setUv(1, scroll + 2.0F).setOverlay(0).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        vc.addVertex(pose, dx, dy - w, dz).setColor(155, 66, 232, 190).setUv(0, scroll + 2.0F).setOverlay(0).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);

        poseStack.popPose();
    }
}
