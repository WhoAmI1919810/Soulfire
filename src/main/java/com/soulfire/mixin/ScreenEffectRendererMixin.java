package com.soulfire.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import com.soulfire.client.SoulBurnClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Renders animated cyan Soul Fire tongues along the lower edge of the first-person view
 * ONLY when the local player is actually ignited by Soul Fire (NOT merely afflicted with Soul Burn status effect).
 */
@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectRendererMixin {
    @Unique
    private static final ResourceLocation SOULFIRE_HUD_SPRITE =
            ResourceLocation.withDefaultNamespace("block/soul_fire_1");

    @Inject(method = "renderScreenEffect", at = @At("TAIL"))
    private static void soulfire$renderFirstPersonSoulBurn(Minecraft minecraft, PoseStack poseStack, CallbackInfo ci) {
        Player player = minecraft.player;
        if (player == null || player.isSpectator() || player.isOnFire()) return;
        if (!SoulBurnClientState.isOnSoulFire(player)) return;

        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.depthFunc(519);
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();

        TextureAtlasSprite sprite = minecraft.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(SOULFIRE_HUD_SPRITE);
        RenderSystem.setShaderTexture(0, sprite.atlasLocation());

        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float um = (u0 + u1) / 2.0F;
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();
        float vm = (v0 + v1) / 2.0F;
        float shrink = sprite.uvShrinkRatio();
        float su0 = Mth.lerp(shrink, u0, um);
        float su1 = Mth.lerp(shrink, u1, um);
        float sv0 = Mth.lerp(shrink, v0, vm);
        float sv1 = Mth.lerp(shrink, v1, vm);

        boolean reinforced = SoulBurnClientState.isReinforced(player);
        float alpha = reinforced ? 0.88F : 0.78F;

        for (int i = 0; i < 2; i++) {
            poseStack.pushPose();
            poseStack.translate((float) (-(i * 2 - 1)) * 0.26F, -0.36F, 0.0F);
            poseStack.mulPose(Axis.YP.rotationDegrees((float) (i * 2 - 1) * 10.0F));
            Matrix4f mat = poseStack.last().pose();
            BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            bb.addVertex(mat, -0.5F, -0.5F, -0.5F).setUv(su1, sv1).setColor(0.85F, 1.0F, 1.0F, alpha);
            bb.addVertex(mat, 0.5F, -0.5F, -0.5F).setUv(su0, sv1).setColor(0.85F, 1.0F, 1.0F, alpha);
            bb.addVertex(mat, 0.5F, 0.5F, -0.5F).setUv(su0, sv0).setColor(0.85F, 1.0F, 1.0F, alpha);
            bb.addVertex(mat, -0.5F, 0.5F, -0.5F).setUv(su1, sv0).setColor(0.85F, 1.0F, 1.0F, alpha);
            BufferUploader.drawWithShader(bb.buildOrThrow());
            poseStack.popPose();
        }

        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        RenderSystem.depthFunc(515);
    }
}
