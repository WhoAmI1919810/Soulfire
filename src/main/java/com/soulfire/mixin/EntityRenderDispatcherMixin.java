package com.soulfire.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.soulfire.client.SoulBurnClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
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
 * Renders animated vanilla cyan Soul Fire flames around any entity afflicted with Soul Burn
 * (visually distinct from orange vanilla fire!).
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
    private <E extends Entity> void soulfire$renderSoulBurnOverlay(
            E entity, double x, double y, double z, float rotationYaw, float partialTicks,
            PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
        if (!SoulBurnClientState.isSoulBurning(entity)) return;

        poseStack.pushPose();
        poseStack.translate(x, y, z);
        soulfire$drawBlueFlame(poseStack, buffer, entity, this.cameraOrientation);
        poseStack.popPose();
    }

    @Unique
    private static void soulfire$drawBlueFlame(PoseStack poseStack, MultiBufferSource buffer,
                                               Entity entity, Quaternionf cameraRot) {
        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        TextureAtlasSprite sprite0 = atlas.apply(SOULFIRE_SPRITE_0);
        TextureAtlasSprite sprite1 = atlas.apply(SOULFIRE_SPRITE_1);

        poseStack.pushPose();
        float scale = entity.getBbWidth() * 1.4F;
        poseStack.scale(scale, scale, scale);
        float halfW = 0.5F;
        float height = entity.getBbHeight() / scale;
        float yOff = 0.0F;

        // Face camera horizontally just like vanilla EntityRenderDispatcher.renderFlame
        poseStack.mulPose(Axis.YP.rotationDegrees(-Minecraft.getInstance().gameRenderer.getMainCamera().getYRot()));
        poseStack.translate(0.0F, 0.0F, -0.3F + (float) ((int) height) * 0.02F);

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
    private static void soulfire$fireVertex(PoseStack.Pose pose, VertexConsumer consumer,
                                            float x, float y, float z, float u, float v) {
        consumer.addVertex(pose, x, y, z)
                .setColor(255, 255, 255, 255)
                .setUv(u, v)
                .setUv1(0, 10)
                .setLight(240)
                .setNormal(0.0F, 1.0F, 0.0F);
    }
}
