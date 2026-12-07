package com.soulfire.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.soulfire.SoulfireMod;
import com.soulfire.entity.CinderedSkeletonEntity;
import net.minecraft.client.model.SkeletonModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;

/**
 * Renders Cindered Skeleton with charred bone + cyan crack skin and an emissive EyesLayer
 * for its glowing cyan eye sockets & ribcage soulfire core; collapses flat during ASH_PILE phase!
 */
public class CinderedSkeletonRenderer extends HumanoidMobRenderer<CinderedSkeletonEntity, SkeletonModel<CinderedSkeletonEntity>> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "textures/entity/cindered_skeleton.png");
    private static final RenderType EMISSIVE_EYES = RenderType.eyes(
            ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "textures/entity/cindered_skeleton_eyes.png"));

    public CinderedSkeletonRenderer(EntityRendererProvider.Context context) {
        super(context, new SkeletonModel<>(context.bakeLayer(ModelLayers.SKELETON)), 0.5F);
        this.addLayer(new CinderedSkeletonEyesLayer(this));
        this.addLayer(new HumanoidArmorLayer<>(
                this,
                new SkeletonModel<>(context.bakeLayer(ModelLayers.SKELETON_INNER_ARMOR)),
                new SkeletonModel<>(context.bakeLayer(ModelLayers.SKELETON_OUTER_ARMOR)),
                context.getModelManager()
        ));
    }

    private static final class CinderedSkeletonEyesLayer
            extends EyesLayer<CinderedSkeletonEntity, SkeletonModel<CinderedSkeletonEntity>> {
        private CinderedSkeletonEyesLayer(RenderLayerParent<CinderedSkeletonEntity, SkeletonModel<CinderedSkeletonEntity>> parent) {
            super(parent);
        }

        @Override
        public RenderType renderType() {
            return EMISSIVE_EYES;
        }
    }

    @Override
    public ResourceLocation getTextureLocation(CinderedSkeletonEntity entity) {
        return TEXTURE;
    }

    @Override
    protected void setupRotations(CinderedSkeletonEntity entity, PoseStack poseStack, float bob, float yBodyRot,
                                  float partialTick, float scale) {
        int phase = entity.getPhase();
        if (phase == CinderedSkeletonEntity.PHASE_ASH_PILE) {
            float tremble = (float) Math.sin((entity.tickCount + partialTick) * 1.9F) * 0.04F;
            poseStack.translate(tremble, 0.18F, -tremble);
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yBodyRot));
            poseStack.mulPose(Axis.XP.rotationDegrees(88.0F));
            poseStack.scale(0.95F, 0.95F, 0.35F);
            return;
        }
        if (phase == CinderedSkeletonEntity.PHASE_REVIVING) {
            float progress = 1.0F - (entity.getAshTicks() / 20.0F);
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yBodyRot));
            poseStack.mulPose(Axis.XP.rotationDegrees(88.0F * (1.0F - progress)));
            return;
        }
        super.setupRotations(entity, poseStack, bob, yBodyRot, partialTick, scale);
    }

    @Override
    public void render(CinderedSkeletonEntity entity, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }
}
