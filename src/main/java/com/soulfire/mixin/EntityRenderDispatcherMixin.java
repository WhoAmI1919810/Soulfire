package com.soulfire.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.soulfire.client.SoulBurnClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.InventoryMenu;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Renders full-bright blue Soul Fire flames ONLY on entities actually ignited by Soul Fire
 * (or primed Soul TNT), keeping Soul Burn (MobEffect) cleanly distinct with non-obstructive orbiting blue particles!
 * Also renders a crisp cyan glow on flying Soul Arrows.
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
    @Shadow
    private Quaternionf cameraOrientation;

    @Unique
    private static final ResourceLocation SOULFIRE_SPRITE_0 = ResourceLocation.withDefaultNamespace("block/soul_fire_0");
    @Unique
    private static final ResourceLocation SOULFIRE_SPRITE_1 = ResourceLocation.withDefaultNamespace("block/soul_fire_1");

    @Inject(method = "render", at = @At("TAIL"))
    private <E extends Entity> void soulfire$renderSoulFireOverlay(
            E entity, double x, double y, double z, float rotationYaw, float partialTicks,
            PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {

        boolean onSoulFire = SoulBurnClientState.isOnSoulFire(entity);
        boolean soulArrow = !onSoulFire && SoulBurnClientState.isSoulArrow(entity);
        if (!onSoulFire && !soulArrow) return;

        Minecraft mc = Minecraft.getInstance();
        if (onSoulFire && entity == mc.player && mc.options.getCameraType().isFirstPerson()) {
            // First-person local player gets ScreenEffectRendererMixin blue flame HUD instead of blocking view!
            return;
        }

        poseStack.pushPose();
        poseStack.translate(x, y, z);

        if (onSoulFire) {
            boolean reinforced = SoulBurnClientState.isReinforced(entity);
            Quaternionf yawBillboard = Mth.rotationAroundAxis(Mth.Y_AXIS, this.cameraOrientation, new Quaternionf());
            soulfire$drawBlueFlame(poseStack, buffer, entity, yawBillboard, reinforced);
        } else {
            soulfire$drawSoulArrowGlow(poseStack, buffer, entity, partialTicks);
        }

        poseStack.popPose();
    }

    @Unique
    private static void soulfire$drawBlueFlame(PoseStack poseStack, MultiBufferSource buffer,
                                               Entity entity, Quaternionf quaternion, boolean reinforced) {
        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        TextureAtlasSprite sprite0 = atlas.apply(SOULFIRE_SPRITE_0);
        TextureAtlasSprite sprite1 = atlas.apply(SOULFIRE_SPRITE_1);

        poseStack.pushPose();
        float scale = entity.getBbWidth() * (reinforced ? 1.50F : 1.40F);
        poseStack.scale(scale, scale, scale);
        float halfW = 0.5F;
        float height = (entity.getBbHeight() * (reinforced ? 1.06F : 1.0F)) / scale;
        float yOff = 0.0F;

        // Exact vanilla EntityRenderDispatcher.renderFlame orientation (+0.3F toward camera so never backface-culled)
        poseStack.mulPose(quaternion);
        poseStack.translate(0.0F, 0.0F, 0.3F - (float) ((int) height) * 0.02F);

        float zOff = 0.0F;
        int layer = 0;
        VertexConsumer consumer = buffer.getBuffer(Sheets.cutoutBlockSheet());
        PoseStack.Pose pose = poseStack.last();

        while (height > 0.0F) {
            TextureAtlasSprite sprite = (layer % 2 == 0) ? sprite0 : sprite1;
            float u0 = sprite.getU0();
            float v0 = sprite.getV0();
            float u1 = sprite.getU1();
            float v1 = sprite.getV1();
            if (layer / 2 % 2 == 0) {
                float tmp = u1;
                u1 = u0;
                u0 = tmp;
            }
            soulfire$fireVertex(pose, consumer, -halfW, -yOff, zOff, u1, v1);
            soulfire$fireVertex(pose, consumer, halfW, -yOff, zOff, u0, v1);
            soulfire$fireVertex(pose, consumer, halfW, 1.4F - yOff, zOff, u0, v0);
            soulfire$fireVertex(pose, consumer, -halfW, 1.4F - yOff, zOff, u1, v0);
            height -= 0.45F;
            yOff -= 0.45F;
            halfW *= 0.9F;
            zOff -= 0.03F;
            layer++;
        }
        poseStack.popPose();
    }

    @Unique
    private static void soulfire$drawSoulArrowGlow(PoseStack poseStack, MultiBufferSource buffer,
                                                   Entity entity, float partialTicks) {
        float r = 0.14F;
        float spin = (entity.tickCount + partialTicks) * 0.35F;
        VertexConsumer addVc = buffer.getBuffer(RenderType.lightning());
        PoseStack.Pose pose = poseStack.last();
        for (int i = 0; i < 4; i++) {
            float a0 = spin + (float) (i * Math.PI * 0.5);
            float a1 = spin + (float) ((i + 1) * Math.PI * 0.5);
            float x0 = Mth.cos(a0) * r, z0 = Mth.sin(a0) * r;
            float x1 = Mth.cos(a1) * r, z1 = Mth.sin(a1) * r;
            addVc.addVertex(pose, x0, 0.05F, z0).setColor(73, 240, 255, 190);
            addVc.addVertex(pose, x1, 0.05F, z1).setColor(73, 240, 255, 190);
            addVc.addVertex(pose, 0, 0.22F, 0).setColor(210, 255, 255, 210);
            addVc.addVertex(pose, 0, 0.22F, 0).setColor(210, 255, 255, 210);
        }
    }

    @Unique
    private static void soulfire$fireVertex(PoseStack.Pose pose, VertexConsumer consumer,
                                            float x, float y, float z, float u, float v) {
        consumer.addVertex(pose, x, y, z)
                .setColor(255, 255, 255, 255)
                .setUv(u, v)
                .setUv1(0, 10)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 0.0F, 1.0F, 0.0F);
    }
}
