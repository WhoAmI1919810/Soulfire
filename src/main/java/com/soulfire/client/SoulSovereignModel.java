package com.soulfire.client;

import com.soulfire.SoulfireMod;
import com.soulfire.entity.SoulSovereignEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Exact 94-part, 415-cube Minecraft 1.21.1 HierarchicalModel for The Soul Sovereign (泣魂执火者),
 * generated directly from the approved Soulfire v2 blueprint (512x512 atlas).
 */
public class SoulSovereignModel extends HierarchicalModel<SoulSovereignEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "soul_sovereign"),
            "main"
    );

    private final ModelPart root;
    private final ModelPart modelRoot;
    private final ModelPart part_carapace;
    private final ModelPart part_exposed_plume;
    private final ModelPart part_heart;
    private final ModelPart part_hood;
    private final ModelPart part_left_arm;
    private final ModelPart part_left_ribs;
    private final ModelPart part_mantle;
    private final ModelPart part_right_arm;
    private final ModelPart part_right_ribs;
    private final ModelPart part_staff;
    private final ModelPart part_ward_0;
    private final ModelPart part_ward_1;
    private final ModelPart part_ward_2;
    private final ModelPart part_ward_3;
    private final ModelPart part_ward_4;
    private final ModelPart part_ward_5;
    private final ModelPart part_ward_6;
    private final ModelPart part_ward_7;
    private final ModelPart part_ward_8;

    public SoulSovereignModel(ModelPart root) {
        this.root = root;
        this.modelRoot = root.getChild("root");
        this.part_carapace = this.modelRoot.getChild("mantle").getChild("carapace");
        this.part_exposed_plume = this.modelRoot.getChild("mantle").getChild("heart").getChild("exposed_plume");
        this.part_heart = this.modelRoot.getChild("mantle").getChild("heart");
        this.part_hood = this.modelRoot.getChild("mantle").getChild("hood");
        this.part_left_arm = this.modelRoot.getChild("mantle").getChild("left_arm");
        this.part_left_ribs = this.modelRoot.getChild("mantle").getChild("left_ribs");
        this.part_mantle = this.modelRoot.getChild("mantle");
        this.part_right_arm = this.modelRoot.getChild("mantle").getChild("right_arm");
        this.part_right_ribs = this.modelRoot.getChild("mantle").getChild("right_ribs");
        this.part_staff = this.modelRoot.getChild("mantle").getChild("right_arm").getChild("right_hand").getChild("staff");
        this.part_ward_0 = this.modelRoot.getChild("mantle").getChild("carapace").getChild("ward_0");
        this.part_ward_1 = this.modelRoot.getChild("mantle").getChild("carapace").getChild("ward_1");
        this.part_ward_2 = this.modelRoot.getChild("mantle").getChild("carapace").getChild("ward_2");
        this.part_ward_3 = this.modelRoot.getChild("mantle").getChild("carapace").getChild("ward_3");
        this.part_ward_4 = this.modelRoot.getChild("mantle").getChild("carapace").getChild("ward_4");
        this.part_ward_5 = this.modelRoot.getChild("mantle").getChild("carapace").getChild("ward_5");
        this.part_ward_6 = this.modelRoot.getChild("mantle").getChild("carapace").getChild("ward_6");
        this.part_ward_7 = this.modelRoot.getChild("mantle").getChild("carapace").getChild("ward_7");
        this.part_ward_8 = this.modelRoot.getChild("mantle").getChild("carapace").getChild("ward_8");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition meshRoot = mesh.getRoot();
        PartDefinition p0 = meshRoot.addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 24.00000F, 0.0F, 0.0F, 0.0F, 0.0F));
        CubeListBuilder b1 = CubeListBuilder.create();
        b1.texOffs(0, 0).addBox(-2.50000F, -11.00000F, 0.50000F, 5.00000F, 14.00000F, 3.00000F);
        b1.texOffs(18, 0).addBox(-7.00000F, -10.50000F, -1.90000F, 14.00000F, 3.00000F, 5.00000F);
        b1.texOffs(58, 0).addBox(-5.00000F, -0.60000F, -3.00000F, 10.00000F, 2.60000F, 6.00000F);
        b1.texOffs(92, 0).addBox(-5.30000F, -0.30000F, -3.30000F, 10.60000F, 0.80000F, 6.60000F);
        PartDefinition p1 = p0.addOrReplaceChild("mantle", b1, PartPose.offsetAndRotation(0.0F, -26.00000F, 0.0F, 0.0F, 0.0F, 0.0F));
        CubeListBuilder b2 = CubeListBuilder.create();
        b2.texOffs(129, 0).addBox(-0.43000F, 1.29000F, -0.43000F, 0.86000F, 0.86000F, 0.86000F);
        b2.texOffs(135, 0).addBox(-1.29000F, 0.43000F, -1.29000F, 2.58000F, 0.86000F, 2.58000F);
        b2.texOffs(148, 0).addBox(-2.15000F, -0.43000F, -2.15000F, 4.30000F, 0.86000F, 4.30000F);
        b2.texOffs(168, 0).addBox(-1.29000F, -1.29000F, -1.29000F, 2.58000F, 0.86000F, 2.58000F);
        b2.texOffs(181, 0).addBox(-0.43000F, -2.15000F, -0.43000F, 0.86000F, 0.86000F, 0.86000F);
        b2.texOffs(187, 0).addBox(-1.92500F, 0.42000F, -1.85000F, 0.55000F, 2.00000F, 0.50000F);
        PartDefinition p2 = p1.addOrReplaceChild("heart", b2, PartPose.offsetAndRotation(0.0F, -3.25000F, -2.65000F, 0.0F, -0.38397F, 0.0F));
        add_heart_2(p2);
        CubeListBuilder b14 = CubeListBuilder.create();
        b14.texOffs(455, 0).addBox(-3.75000F, -3.60000F, -3.00000F, 7.50000F, 5.20000F, 6.00000F);
        b14.texOffs(484, 0).addBox(-2.85000F, 1.05000F, -2.40000F, 5.70000F, 1.90000F, 4.80000F);
        b14.texOffs(0, 19).addBox(-3.30000F, -1.00000F, -3.40500F, 2.60000F, 2.00000F, 0.65000F);
        b14.texOffs(9, 19).addBox(-2.77500F, -0.30000F, -3.64500F, 1.55000F, 0.80000F, 0.35000F);
        b14.texOffs(15, 19).addBox(-2.72500F, 0.50000F, -3.33000F, 0.65000F, 1.50000F, 0.40000F);
        b14.texOffs(20, 19).addBox(-2.61500F, -0.90500F, -3.65000F, 0.53000F, 0.67000F, 0.40000F);
        b14.texOffs(24, 19).addBox(-2.69500F, -1.53500F, -3.46000F, 0.29000F, 0.35000F, 0.30000F);
        b14.texOffs(28, 19).addBox(0.70000F, -1.00000F, -3.40500F, 2.60000F, 2.00000F, 0.65000F);
        b14.texOffs(37, 19).addBox(1.22500F, -0.30000F, -3.64500F, 1.55000F, 0.80000F, 0.35000F);
        b14.texOffs(43, 19).addBox(2.07500F, 0.50000F, -3.33000F, 0.65000F, 1.50000F, 0.40000F);
        b14.texOffs(48, 19).addBox(2.08500F, -0.90500F, -3.65000F, 0.53000F, 0.67000F, 0.40000F);
        b14.texOffs(52, 19).addBox(2.40500F, -1.53500F, -3.46000F, 0.29000F, 0.35000F, 0.30000F);
        b14.texOffs(56, 19).addBox(-0.50000F, 0.30000F, -3.40000F, 1.00000F, 1.40000F, 0.50000F);
        b14.texOffs(61, 19).addBox(-2.35000F, 1.90000F, -2.95000F, 0.70000F, 1.00000F, 0.80000F);
        b14.texOffs(66, 19).addBox(-0.95000F, 1.90000F, -2.95000F, 0.70000F, 1.00000F, 0.80000F);
        b14.texOffs(71, 19).addBox(0.65000F, 1.90000F, -2.95000F, 0.70000F, 1.00000F, 0.80000F);
        b14.texOffs(76, 19).addBox(1.85000F, 1.90000F, -2.95000F, 0.70000F, 1.00000F, 0.80000F);
        b14.texOffs(81, 19).addBox(-5.00000F, -5.50000F, -4.50000F, 10.00000F, 2.00000F, 9.00000F);
        b14.texOffs(121, 19).addBox(-5.00000F, -4.00000F, 2.80000F, 10.00000F, 6.00000F, 2.00000F);
        b14.texOffs(147, 19).addBox(-5.60000F, -4.20000F, -4.00000F, 2.00000F, 7.00000F, 8.00000F);
        b14.texOffs(169, 19).addBox(3.60000F, -4.10000F, -3.10000F, 2.00000F, 8.00000F, 7.00000F);
        PartDefinition p14 = p1.addOrReplaceChild("hood", b14, PartPose.offsetAndRotation(0.0F, -15.00000F, 0.0F, 0.0F, 0.0F, 0.0F));
        add_hood_14(p14);
        PartDefinition p25 = p1.addOrReplaceChild("right_ribs", CubeListBuilder.create(), PartPose.offsetAndRotation(-5.00000F, -6.00000F, 0.0F, 0.0F, 0.0F, 0.0F));
        add_right_ribs_25(p25);
        CubeListBuilder b32 = CubeListBuilder.create();
        b32.texOffs(166, 36).addBox(-1.35000F, -0.50000F, -1.50000F, 2.70000F, 7.00000F, 3.00000F);
        b32.texOffs(180, 36).addBox(-4.00000F, -2.30000F, -3.50000F, 8.00000F, 3.40000F, 7.00000F);
        b32.texOffs(212, 36).addBox(-2.25000F, -0.93500F, -3.75000F, 3.30000F, 0.57000F, 0.40000F);
        b32.texOffs(222, 36).addBox(-2.20000F, -1.23500F, -3.83000F, 1.30000F, 0.53000F, 0.36000F);
        b32.texOffs(228, 36).addBox(-3.50000F, 0.0F, -0.75000F, 3.00000F, 6.00000F, 3.50000F);
        PartDefinition p32 = p1.addOrReplaceChild("right_arm", b32, PartPose.offsetAndRotation(-8.50000F, -9.00000F, 0.0F, 0.0F, 0.0F, 0.29671F));
        add_right_arm_32(p32);
        PartDefinition p44 = p1.addOrReplaceChild("left_ribs", CubeListBuilder.create(), PartPose.offsetAndRotation(5.00000F, -6.00000F, 0.0F, 0.0F, 0.0F, 0.0F));
        add_left_ribs_44(p44);
        CubeListBuilder b51 = CubeListBuilder.create();
        b51.texOffs(236, 72).addBox(-1.35000F, -0.50000F, -1.50000F, 2.70000F, 7.00000F, 3.00000F);
        b51.texOffs(250, 72).addBox(-4.00000F, -2.30000F, -3.50000F, 8.00000F, 3.40000F, 7.00000F);
        b51.texOffs(282, 72).addBox(-1.05000F, -0.93500F, -3.75000F, 3.30000F, 0.57000F, 0.40000F);
        b51.texOffs(292, 72).addBox(0.90000F, -1.23500F, -3.83000F, 1.30000F, 0.53000F, 0.36000F);
        b51.texOffs(298, 72).addBox(0.50000F, 0.0F, -0.75000F, 3.00000F, 6.00000F, 3.50000F);
        PartDefinition p51 = p1.addOrReplaceChild("left_arm", b51, PartPose.offsetAndRotation(8.50000F, -9.00000F, 0.0F, 0.0F, 0.0F, -0.29671F));
        add_left_arm_51(p51);
        CubeListBuilder b67 = CubeListBuilder.create();
        b67.texOffs(253, 85).addBox(-1.70000F, 0.0F, -0.60000F, 3.40000F, 12.00000F, 1.20000F);
        b67.texOffs(265, 85).addBox(-1.49500F, 0.0F, -0.87000F, 0.55000F, 12.00000F, 0.40000F);
        b67.texOffs(269, 85).addBox(-0.10000F, 8.60000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b67.texOffs(274, 85).addBox(0.40000F, 7.80000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b67.texOffs(279, 85).addBox(-0.10000F, 7.00000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b67.texOffs(284, 85).addBox(0.66000F, 13.68500F, -1.43000F, 0.48000F, 0.63000F, 0.46000F);
        b67.texOffs(288, 85).addBox(-0.22500F, 11.95000F, -0.50000F, 1.45000F, 1.70000F, 1.00000F);
        PartDefinition p67 = p1.addOrReplaceChild("vestment_0", b67, PartPose.offsetAndRotation(0.0F, 1.00000F, -3.40000F, -0.15708F, 0.0F, -0.10472F));
        add_vestment_0_67(p67);
        CubeListBuilder b69 = CubeListBuilder.create();
        b69.texOffs(350, 85).addBox(-1.70000F, 0.0F, -0.60000F, 3.40000F, 15.00000F, 1.20000F);
        b69.texOffs(362, 85).addBox(-1.49500F, 0.0F, -0.87000F, 0.55000F, 15.00000F, 0.40000F);
        b69.texOffs(366, 85).addBox(-0.10000F, 11.60000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b69.texOffs(371, 85).addBox(0.40000F, 10.80000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b69.texOffs(376, 85).addBox(-0.10000F, 10.00000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b69.texOffs(381, 85).addBox(-0.22500F, 14.95000F, -0.50000F, 1.45000F, 1.70000F, 1.00000F);
        p1.addOrReplaceChild("vestment_1", b69, PartPose.offsetAndRotation(2.70320F, 1.00000F, -2.86026F, -0.15708F, -0.57120F, 0.10472F));
        CubeListBuilder b70 = CubeListBuilder.create();
        b70.texOffs(388, 85).addBox(-1.70000F, 0.0F, -0.60000F, 3.40000F, 12.00000F, 1.20000F);
        b70.texOffs(400, 85).addBox(-1.49500F, 0.0F, -0.87000F, 0.55000F, 12.00000F, 0.40000F);
        b70.texOffs(404, 85).addBox(-0.10000F, 8.60000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b70.texOffs(409, 85).addBox(0.40000F, 7.80000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b70.texOffs(414, 85).addBox(-0.10000F, 7.00000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b70.texOffs(419, 85).addBox(0.66000F, 13.68500F, -1.43000F, 0.48000F, 0.63000F, 0.46000F);
        b70.texOffs(423, 85).addBox(-0.22500F, 11.95000F, -0.50000F, 1.45000F, 1.70000F, 1.00000F);
        PartDefinition p70 = p1.addOrReplaceChild("vestment_2", b70, PartPose.offsetAndRotation(4.54816F, 1.00000F, -1.41241F, -0.15708F, -1.14240F, -0.10472F));
        add_vestment_2_70(p70);
        CubeListBuilder b72 = CubeListBuilder.create();
        b72.texOffs(485, 85).addBox(-1.70000F, 0.0F, -0.60000F, 3.40000F, 17.00000F, 1.20000F);
        b72.texOffs(497, 85).addBox(-1.49500F, 0.0F, -0.87000F, 0.55000F, 17.00000F, 0.40000F);
        b72.texOffs(501, 85).addBox(-0.10000F, 13.60000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b72.texOffs(506, 85).addBox(0.40000F, 12.80000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b72.texOffs(0, 106).addBox(-0.10000F, 12.00000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b72.texOffs(5, 106).addBox(-0.22500F, 16.95000F, -0.50000F, 1.45000F, 1.70000F, 1.00000F);
        p1.addOrReplaceChild("vestment_3", b72, PartPose.offsetAndRotation(4.94911F, 1.00000F, 0.48387F, -0.15708F, -1.71360F, 0.10472F));
        CubeListBuilder b73 = CubeListBuilder.create();
        b73.texOffs(12, 106).addBox(-1.70000F, 0.0F, -0.60000F, 3.40000F, 15.00000F, 1.20000F);
        b73.texOffs(24, 106).addBox(-1.49500F, 0.0F, -0.87000F, 0.55000F, 15.00000F, 0.40000F);
        b73.texOffs(28, 106).addBox(-0.10000F, 11.60000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b73.texOffs(33, 106).addBox(0.40000F, 10.80000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b73.texOffs(38, 106).addBox(-0.10000F, 10.00000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b73.texOffs(43, 106).addBox(0.66000F, 16.68500F, -1.43000F, 0.48000F, 0.63000F, 0.46000F);
        b73.texOffs(47, 106).addBox(-0.22500F, 14.95000F, -0.50000F, 1.45000F, 1.70000F, 1.00000F);
        PartDefinition p73 = p1.addOrReplaceChild("vestment_4", b73, PartPose.offsetAndRotation(3.77875F, 1.00000F, 2.22653F, -0.15708F, -2.28479F, -0.10472F));
        add_vestment_4_73(p73);
        CubeListBuilder b75 = CubeListBuilder.create();
        b75.texOffs(109, 106).addBox(-1.70000F, 0.0F, -0.60000F, 3.40000F, 13.00000F, 1.20000F);
        b75.texOffs(121, 106).addBox(-1.49500F, 0.0F, -0.87000F, 0.55000F, 13.00000F, 0.40000F);
        b75.texOffs(125, 106).addBox(-0.10000F, 9.60000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b75.texOffs(130, 106).addBox(0.40000F, 8.80000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b75.texOffs(135, 106).addBox(-0.10000F, 8.00000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b75.texOffs(140, 106).addBox(-0.22500F, 12.95000F, -0.50000F, 1.45000F, 1.70000F, 1.00000F);
        p1.addOrReplaceChild("vestment_5", b75, PartPose.offsetAndRotation(1.40866F, 1.00000F, 3.26228F, -0.15708F, -2.85599F, 0.10472F));
        CubeListBuilder b76 = CubeListBuilder.create();
        b76.texOffs(147, 106).addBox(-1.70000F, 0.0F, -0.60000F, 3.40000F, 16.00000F, 1.20000F);
        b76.texOffs(159, 106).addBox(-1.49500F, 0.0F, -0.87000F, 0.55000F, 16.00000F, 0.40000F);
        b76.texOffs(163, 106).addBox(-0.10000F, 12.60000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b76.texOffs(168, 106).addBox(0.40000F, 11.80000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b76.texOffs(173, 106).addBox(-0.10000F, 11.00000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b76.texOffs(178, 106).addBox(0.66000F, 17.68500F, -1.43000F, 0.48000F, 0.63000F, 0.46000F);
        b76.texOffs(182, 106).addBox(-0.22500F, 15.95000F, -0.50000F, 1.45000F, 1.70000F, 1.00000F);
        PartDefinition p76 = p1.addOrReplaceChild("vestment_6", b76, PartPose.offsetAndRotation(-1.40866F, 1.00000F, 3.26228F, -0.15708F, -3.42719F, -0.10472F));
        add_vestment_6_76(p76);
        CubeListBuilder b78 = CubeListBuilder.create();
        b78.texOffs(244, 106).addBox(-1.70000F, 0.0F, -0.60000F, 3.40000F, 14.00000F, 1.20000F);
        b78.texOffs(256, 106).addBox(-1.49500F, 0.0F, -0.87000F, 0.55000F, 14.00000F, 0.40000F);
        b78.texOffs(260, 106).addBox(-0.10000F, 10.60000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b78.texOffs(265, 106).addBox(0.40000F, 9.80000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b78.texOffs(270, 106).addBox(-0.10000F, 9.00000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b78.texOffs(275, 106).addBox(-0.22500F, 13.95000F, -0.50000F, 1.45000F, 1.70000F, 1.00000F);
        p1.addOrReplaceChild("vestment_7", b78, PartPose.offsetAndRotation(-3.77875F, 1.00000F, 2.22653F, -0.15708F, -3.99839F, 0.10472F));
        CubeListBuilder b79 = CubeListBuilder.create();
        b79.texOffs(282, 106).addBox(-1.70000F, 0.0F, -0.60000F, 3.40000F, 12.00000F, 1.20000F);
        b79.texOffs(294, 106).addBox(-1.49500F, 0.0F, -0.87000F, 0.55000F, 12.00000F, 0.40000F);
        b79.texOffs(298, 106).addBox(-0.10000F, 8.60000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b79.texOffs(303, 106).addBox(0.40000F, 7.80000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b79.texOffs(308, 106).addBox(-0.10000F, 7.00000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b79.texOffs(313, 106).addBox(0.66000F, 13.68500F, -1.43000F, 0.48000F, 0.63000F, 0.46000F);
        b79.texOffs(317, 106).addBox(-0.22500F, 11.95000F, -0.50000F, 1.45000F, 1.70000F, 1.00000F);
        PartDefinition p79 = p1.addOrReplaceChild("vestment_8", b79, PartPose.offsetAndRotation(-4.94911F, 1.00000F, 0.48387F, -0.15708F, -4.56959F, -0.10472F));
        add_vestment_8_79(p79);
        CubeListBuilder b81 = CubeListBuilder.create();
        b81.texOffs(379, 106).addBox(-1.70000F, 0.0F, -0.60000F, 3.40000F, 16.00000F, 1.20000F);
        b81.texOffs(391, 106).addBox(-1.49500F, 0.0F, -0.87000F, 0.55000F, 16.00000F, 0.40000F);
        b81.texOffs(395, 106).addBox(-0.10000F, 12.60000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b81.texOffs(400, 106).addBox(0.40000F, 11.80000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b81.texOffs(405, 106).addBox(-0.10000F, 11.00000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b81.texOffs(410, 106).addBox(-0.22500F, 15.95000F, -0.50000F, 1.45000F, 1.70000F, 1.00000F);
        p1.addOrReplaceChild("vestment_9", b81, PartPose.offsetAndRotation(-4.54816F, 1.00000F, -1.41241F, -0.15708F, -5.14079F, 0.10472F));
        CubeListBuilder b82 = CubeListBuilder.create();
        b82.texOffs(417, 106).addBox(-1.70000F, 0.0F, -0.60000F, 3.40000F, 14.00000F, 1.20000F);
        b82.texOffs(429, 106).addBox(-1.49500F, 0.0F, -0.87000F, 0.55000F, 14.00000F, 0.40000F);
        b82.texOffs(433, 106).addBox(-0.10000F, 10.60000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b82.texOffs(438, 106).addBox(0.40000F, 9.80000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b82.texOffs(443, 106).addBox(-0.10000F, 9.00000F, -0.90000F, 0.70000F, 0.80000F, 0.40000F);
        b82.texOffs(448, 106).addBox(0.66000F, 15.68500F, -1.43000F, 0.48000F, 0.63000F, 0.46000F);
        b82.texOffs(452, 106).addBox(-0.22500F, 13.95000F, -0.50000F, 1.45000F, 1.70000F, 1.00000F);
        PartDefinition p82 = p1.addOrReplaceChild("vestment_10", b82, PartPose.offsetAndRotation(-2.70320F, 1.00000F, -2.86026F, -0.15708F, -5.71199F, -0.10472F));
        add_vestment_10_82(p82);
        PartDefinition p84 = p1.addOrReplaceChild("carapace", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, -5.00000F, 0.0F, 0.0F, 0.0F, 0.0F));
        add_carapace_84(p84);
        return LayerDefinition.create(mesh, 512, 512);
    }

    private static void add_heart_2(PartDefinition p2) {
        CubeListBuilder b3 = CubeListBuilder.create();
        b3.texOffs(192, 0).addBox(-2.30400F, -1.53600F, -1.53600F, 4.60800F, 1.53600F, 3.07200F);
        b3.texOffs(210, 0).addBox(-2.68800F, -2.91200F, -1.28000F, 4.48000F, 1.47200F, 2.56000F);
        b3.texOffs(227, 0).addBox(-2.68800F, -4.51200F, -0.92800F, 1.66400F, 1.98400F, 1.85600F);
        b3.texOffs(237, 0).addBox(-2.79040F, -5.40800F, -0.64000F, 0.92160F, 1.08800F, 1.28000F);
        b3.texOffs(244, 0).addBox(-0.24960F, -4.44800F, -1.05600F, 1.98400F, 2.75200F, 2.11200F);
        b3.texOffs(255, 0).addBox(0.60800F, -5.94560F, -0.76800F, 1.34400F, 1.85600F, 1.53600F);
        b3.texOffs(263, 0).addBox(0.41600F, -6.87360F, -0.51200F, 0.83200F, 1.02400F, 1.02400F);
        b3.texOffs(269, 0).addBox(-1.44000F, -2.36800F, -1.62560F, 2.88000F, 1.92000F, 0.76800F);
        b3.texOffs(279, 0).addBox(-0.94080F, -3.28320F, -1.75360F, 1.34400F, 2.11200F, 0.76800F);
        b3.texOffs(286, 0).addBox(-0.89600F, -1.79840F, -1.95840F, 0.76800F, 1.08800F, 0.43520F);
        p2.addOrReplaceChild("heart_fire", b3, PartPose.offsetAndRotation(0.0F, 1.60000F, -1.35000F, 0.0F, 0.0F, 0.0F));
        CubeListBuilder b4 = CubeListBuilder.create();
        b4.texOffs(291, 0).addBox(-2.97000F, -1.98000F, -1.98000F, 5.94000F, 1.98000F, 3.96000F);
        b4.texOffs(313, 0).addBox(-3.46500F, -3.75375F, -1.65000F, 5.77500F, 1.89750F, 3.30000F);
        b4.texOffs(334, 0).addBox(-3.46500F, -5.81625F, -1.19625F, 2.14500F, 2.55750F, 2.39250F);
        b4.texOffs(346, 0).addBox(-3.59700F, -6.97125F, -0.82500F, 1.18800F, 1.40250F, 1.65000F);
        b4.texOffs(354, 0).addBox(-0.32175F, -5.73375F, -1.36125F, 2.55750F, 3.54750F, 2.72250F);
        b4.texOffs(367, 0).addBox(0.78375F, -7.66425F, -0.99000F, 1.73250F, 2.39250F, 1.98000F);
        b4.texOffs(377, 0).addBox(0.53625F, -8.86050F, -0.66000F, 1.07250F, 1.32000F, 1.32000F);
        b4.texOffs(384, 0).addBox(-1.85625F, -3.05250F, -2.09550F, 3.71250F, 2.47500F, 0.99000F);
        b4.texOffs(396, 0).addBox(-1.21275F, -4.23225F, -2.26050F, 1.73250F, 2.72250F, 0.99000F);
        b4.texOffs(404, 0).addBox(-1.15500F, -2.31825F, -2.52450F, 0.99000F, 1.40250F, 0.56100F);
        PartDefinition p4 = p2.addOrReplaceChild("exposed_plume", b4, PartPose.offsetAndRotation(0.0F, -0.80000F, -2.10000F, 0.31416F, 0.0F, 0.26180F));
        CubeListBuilder b5 = CubeListBuilder.create();
        b5.texOffs(410, 0).addBox(-0.27500F, -0.70000F, -0.27500F, 0.55000F, 1.40000F, 0.55000F);
        p4.addOrReplaceChild("splinter_0", b5, PartPose.offsetAndRotation(0.0F, 0.0F, -4.00000F, 0.20944F, 0.0F, 0.0F));
        CubeListBuilder b6 = CubeListBuilder.create();
        b6.texOffs(415, 0).addBox(-0.27500F, -0.70000F, -0.27500F, 0.55000F, 1.40000F, 0.55000F);
        p4.addOrReplaceChild("splinter_1", b6, PartPose.offsetAndRotation(4.72824F, -0.95000F, 2.94957F, 0.20944F, 0.0F, -0.54105F));
        CubeListBuilder b7 = CubeListBuilder.create();
        b7.texOffs(420, 0).addBox(-0.27500F, -0.70000F, -0.27500F, 0.55000F, 1.40000F, 0.55000F);
        p4.addOrReplaceChild("splinter_2", b7, PartPose.offsetAndRotation(-6.97315F, -1.90000F, -0.35000F, 0.20944F, 0.0F, -1.08210F));
        CubeListBuilder b8 = CubeListBuilder.create();
        b8.texOffs(425, 0).addBox(-0.27500F, -0.70000F, -0.27500F, 0.55000F, 1.40000F, 0.55000F);
        p4.addOrReplaceChild("splinter_3", b8, PartPose.offsetAndRotation(5.55568F, -2.85000F, -2.43341F, 0.20944F, 0.0F, -1.62316F));
        CubeListBuilder b9 = CubeListBuilder.create();
        b9.texOffs(430, 0).addBox(-0.27500F, -0.70000F, -0.27500F, 0.55000F, 1.40000F, 0.55000F);
        p4.addOrReplaceChild("splinter_4", b9, PartPose.offsetAndRotation(-1.22029F, -3.80000F, 3.93875F, 0.20944F, 0.0F, -2.16421F));
        CubeListBuilder b10 = CubeListBuilder.create();
        b10.texOffs(435, 0).addBox(-0.27500F, -0.70000F, -0.27500F, 0.55000F, 1.40000F, 0.55000F);
        p4.addOrReplaceChild("splinter_5", b10, PartPose.offsetAndRotation(-3.75601F, -4.75000F, -3.37542F, 0.20944F, 0.0F, -2.70526F));
        CubeListBuilder b11 = CubeListBuilder.create();
        b11.texOffs(440, 0).addBox(-0.27500F, -0.70000F, -0.27500F, 0.55000F, 1.40000F, 0.55000F);
        p4.addOrReplaceChild("splinter_6", b11, PartPose.offsetAndRotation(6.75960F, -5.70000F, 1.03927F, 0.20944F, 0.0F, -3.24631F));
        CubeListBuilder b12 = CubeListBuilder.create();
        b12.texOffs(445, 0).addBox(-0.27500F, -0.70000F, -0.27500F, 0.55000F, 1.40000F, 0.55000F);
        p4.addOrReplaceChild("splinter_7", b12, PartPose.offsetAndRotation(-6.21297F, -6.65000F, 1.84271F, 0.20944F, 0.0F, -3.78736F));
        CubeListBuilder b13 = CubeListBuilder.create();
        b13.texOffs(450, 0).addBox(-0.27500F, -0.70000F, -0.27500F, 0.55000F, 1.40000F, 0.55000F);
        p4.addOrReplaceChild("splinter_8", b13, PartPose.offsetAndRotation(2.40320F, -7.60000F, -3.75688F, 0.20944F, 0.0F, -4.32842F));
    }
    private static void add_hood_14(PartDefinition p14) {
        CubeListBuilder b15 = CubeListBuilder.create();
        b15.texOffs(189, 19).addBox(-0.80000F, -2.10000F, -0.80000F, 1.60000F, 4.20000F, 1.60000F);
        b15.texOffs(198, 19).addBox(-0.60000F, -2.50000F, -0.60000F, 1.20000F, 1.20000F, 1.20000F);
        b15.texOffs(205, 19).addBox(-0.27500F, 2.60000F, -0.27500F, 0.55000F, 1.00000F, 0.55000F);
        PartDefinition p15 = p14.addOrReplaceChild("crown_0", b15, PartPose.offsetAndRotation(0.0F, -9.10000F, -4.00000F, 0.22689F, 0.0F, 0.0F));
        CubeListBuilder b16 = CubeListBuilder.create();
        b16.texOffs(210, 19).addBox(-1.09800F, -0.73200F, -0.73200F, 2.19600F, 0.73200F, 1.46400F);
        b16.texOffs(220, 19).addBox(-1.28100F, -1.38775F, -0.61000F, 2.13500F, 0.70150F, 1.22000F);
        b16.texOffs(229, 19).addBox(-1.28100F, -2.15025F, -0.44225F, 0.79300F, 0.94550F, 0.88450F);
        b16.texOffs(235, 19).addBox(-1.32980F, -2.57725F, -0.30500F, 0.43920F, 0.51850F, 0.61000F);
        b16.texOffs(240, 19).addBox(-0.11895F, -2.11975F, -0.50325F, 0.94550F, 1.31150F, 1.00650F);
        b16.texOffs(246, 19).addBox(0.28975F, -2.83345F, -0.36600F, 0.64050F, 0.88450F, 0.73200F);
        b16.texOffs(251, 19).addBox(0.19825F, -3.27570F, -0.24400F, 0.39650F, 0.48800F, 0.48800F);
        b16.texOffs(255, 19).addBox(-0.68625F, -1.12850F, -0.77470F, 1.37250F, 0.91500F, 0.36600F);
        b16.texOffs(261, 19).addBox(-0.44835F, -1.56465F, -0.83570F, 0.64050F, 1.00650F, 0.36600F);
        b16.texOffs(266, 19).addBox(-0.42700F, -0.85705F, -0.93330F, 0.36600F, 0.51850F, 0.20740F);
        p15.addOrReplaceChild("crown_fire_0", b16, PartPose.offsetAndRotation(0.0F, 0.70000F, -0.60000F, 0.0F, 0.0F, 0.0F));
        CubeListBuilder b17 = CubeListBuilder.create();
        b17.texOffs(270, 19).addBox(-0.80000F, -2.10000F, -0.80000F, 1.60000F, 4.20000F, 1.60000F);
        b17.texOffs(279, 19).addBox(-0.60000F, -2.50000F, -0.60000F, 1.20000F, 1.20000F, 1.20000F);
        b17.texOffs(286, 19).addBox(-0.27500F, 2.60000F, -0.27500F, 0.55000F, 1.00000F, 0.55000F);
        PartDefinition p17 = p14.addOrReplaceChild("crown_1", b17, PartPose.offsetAndRotation(5.70634F, -8.61631F, -1.23607F, 0.07011F, 0.0F, 0.34858F));
        CubeListBuilder b18 = CubeListBuilder.create();
        b18.texOffs(291, 19).addBox(-1.09800F, -0.73200F, -0.73200F, 2.19600F, 0.73200F, 1.46400F);
        b18.texOffs(301, 19).addBox(-1.28100F, -1.38775F, -0.61000F, 2.13500F, 0.70150F, 1.22000F);
        b18.texOffs(310, 19).addBox(-1.28100F, -2.15025F, -0.44225F, 0.79300F, 0.94550F, 0.88450F);
        b18.texOffs(316, 19).addBox(-1.32980F, -2.57725F, -0.30500F, 0.43920F, 0.51850F, 0.61000F);
        b18.texOffs(321, 19).addBox(-0.11895F, -2.11975F, -0.50325F, 0.94550F, 1.31150F, 1.00650F);
        b18.texOffs(327, 19).addBox(0.28975F, -2.83345F, -0.36600F, 0.64050F, 0.88450F, 0.73200F);
        b18.texOffs(332, 19).addBox(0.19825F, -3.27570F, -0.24400F, 0.39650F, 0.48800F, 0.48800F);
        b18.texOffs(336, 19).addBox(-0.68625F, -1.12850F, -0.77470F, 1.37250F, 0.91500F, 0.36600F);
        b18.texOffs(342, 19).addBox(-0.44835F, -1.56465F, -0.83570F, 0.64050F, 1.00650F, 0.36600F);
        b18.texOffs(347, 19).addBox(-0.42700F, -0.85705F, -0.93330F, 0.36600F, 0.51850F, 0.20740F);
        p17.addOrReplaceChild("crown_fire_1", b18, PartPose.offsetAndRotation(0.0F, 0.70000F, -0.60000F, 0.0F, -0.38397F, 0.0F));
        CubeListBuilder b19 = CubeListBuilder.create();
        b19.texOffs(351, 19).addBox(-0.80000F, -2.10000F, -0.80000F, 1.60000F, 4.20000F, 1.60000F);
        b19.texOffs(360, 19).addBox(-0.60000F, -2.50000F, -0.60000F, 1.20000F, 1.20000F, 1.20000F);
        b19.texOffs(367, 19).addBox(-0.27500F, 2.60000F, -0.27500F, 0.55000F, 1.00000F, 0.55000F);
        PartDefinition p19 = p14.addOrReplaceChild("crown_2", b19, PartPose.offsetAndRotation(3.52671F, -7.83369F, 3.23607F, -0.18356F, 0.0F, 0.21543F));
        CubeListBuilder b20 = CubeListBuilder.create();
        b20.texOffs(372, 19).addBox(-1.09800F, -0.73200F, -0.73200F, 2.19600F, 0.73200F, 1.46400F);
        b20.texOffs(382, 19).addBox(-1.28100F, -1.38775F, -0.61000F, 2.13500F, 0.70150F, 1.22000F);
        b20.texOffs(391, 19).addBox(-1.28100F, -2.15025F, -0.44225F, 0.79300F, 0.94550F, 0.88450F);
        b20.texOffs(397, 19).addBox(-1.32980F, -2.57725F, -0.30500F, 0.43920F, 0.51850F, 0.61000F);
        b20.texOffs(402, 19).addBox(-0.11895F, -2.11975F, -0.50325F, 0.94550F, 1.31150F, 1.00650F);
        b20.texOffs(408, 19).addBox(0.28975F, -2.83345F, -0.36600F, 0.64050F, 0.88450F, 0.73200F);
        b20.texOffs(413, 19).addBox(0.19825F, -3.27570F, -0.24400F, 0.39650F, 0.48800F, 0.48800F);
        b20.texOffs(417, 19).addBox(-0.68625F, -1.12850F, -0.77470F, 1.37250F, 0.91500F, 0.36600F);
        b20.texOffs(423, 19).addBox(-0.44835F, -1.56465F, -0.83570F, 0.64050F, 1.00650F, 0.36600F);
        b20.texOffs(428, 19).addBox(-0.42700F, -0.85705F, -0.93330F, 0.36600F, 0.51850F, 0.20740F);
        p19.addOrReplaceChild("crown_fire_2", b20, PartPose.offsetAndRotation(0.0F, 0.70000F, -0.60000F, 0.0F, -0.76794F, 0.0F));
        CubeListBuilder b21 = CubeListBuilder.create();
        b21.texOffs(432, 19).addBox(-0.80000F, -2.10000F, -0.80000F, 1.60000F, 4.20000F, 1.60000F);
        b21.texOffs(441, 19).addBox(-0.60000F, -2.50000F, -0.60000F, 1.20000F, 1.20000F, 1.20000F);
        b21.texOffs(448, 19).addBox(-0.27500F, 2.60000F, -0.27500F, 0.55000F, 1.00000F, 0.55000F);
        PartDefinition p21 = p14.addOrReplaceChild("crown_3", b21, PartPose.offsetAndRotation(-3.52671F, -7.83369F, 3.23607F, -0.18356F, 0.0F, -0.21543F));
        CubeListBuilder b22 = CubeListBuilder.create();
        b22.texOffs(453, 19).addBox(-1.09800F, -0.73200F, -0.73200F, 2.19600F, 0.73200F, 1.46400F);
        b22.texOffs(463, 19).addBox(-1.28100F, -1.38775F, -0.61000F, 2.13500F, 0.70150F, 1.22000F);
        b22.texOffs(472, 19).addBox(-1.28100F, -2.15025F, -0.44225F, 0.79300F, 0.94550F, 0.88450F);
        b22.texOffs(478, 19).addBox(-1.32980F, -2.57725F, -0.30500F, 0.43920F, 0.51850F, 0.61000F);
        b22.texOffs(483, 19).addBox(-0.11895F, -2.11975F, -0.50325F, 0.94550F, 1.31150F, 1.00650F);
        b22.texOffs(489, 19).addBox(0.28975F, -2.83345F, -0.36600F, 0.64050F, 0.88450F, 0.73200F);
        b22.texOffs(494, 19).addBox(0.19825F, -3.27570F, -0.24400F, 0.39650F, 0.48800F, 0.48800F);
        b22.texOffs(498, 19).addBox(-0.68625F, -1.12850F, -0.77470F, 1.37250F, 0.91500F, 0.36600F);
        b22.texOffs(504, 19).addBox(-0.44835F, -1.56465F, -0.83570F, 0.64050F, 1.00650F, 0.36600F);
        b22.texOffs(0, 36).addBox(-0.42700F, -0.85705F, -0.93330F, 0.36600F, 0.51850F, 0.20740F);
        p21.addOrReplaceChild("crown_fire_3", b22, PartPose.offsetAndRotation(0.0F, 0.70000F, -0.60000F, 0.0F, -1.15192F, 0.0F));
        CubeListBuilder b23 = CubeListBuilder.create();
        b23.texOffs(4, 36).addBox(-0.80000F, -2.10000F, -0.80000F, 1.60000F, 4.20000F, 1.60000F);
        b23.texOffs(13, 36).addBox(-0.60000F, -2.50000F, -0.60000F, 1.20000F, 1.20000F, 1.20000F);
        b23.texOffs(20, 36).addBox(-0.27500F, 2.60000F, -0.27500F, 0.55000F, 1.00000F, 0.55000F);
        PartDefinition p23 = p14.addOrReplaceChild("crown_4", b23, PartPose.offsetAndRotation(-5.70634F, -8.61631F, -1.23607F, 0.07011F, 0.0F, -0.34858F));
        CubeListBuilder b24 = CubeListBuilder.create();
        b24.texOffs(25, 36).addBox(-1.09800F, -0.73200F, -0.73200F, 2.19600F, 0.73200F, 1.46400F);
        b24.texOffs(35, 36).addBox(-1.28100F, -1.38775F, -0.61000F, 2.13500F, 0.70150F, 1.22000F);
        b24.texOffs(44, 36).addBox(-1.28100F, -2.15025F, -0.44225F, 0.79300F, 0.94550F, 0.88450F);
        b24.texOffs(50, 36).addBox(-1.32980F, -2.57725F, -0.30500F, 0.43920F, 0.51850F, 0.61000F);
        b24.texOffs(55, 36).addBox(-0.11895F, -2.11975F, -0.50325F, 0.94550F, 1.31150F, 1.00650F);
        b24.texOffs(61, 36).addBox(0.28975F, -2.83345F, -0.36600F, 0.64050F, 0.88450F, 0.73200F);
        b24.texOffs(66, 36).addBox(0.19825F, -3.27570F, -0.24400F, 0.39650F, 0.48800F, 0.48800F);
        b24.texOffs(70, 36).addBox(-0.68625F, -1.12850F, -0.77470F, 1.37250F, 0.91500F, 0.36600F);
        b24.texOffs(76, 36).addBox(-0.44835F, -1.56465F, -0.83570F, 0.64050F, 1.00650F, 0.36600F);
        b24.texOffs(81, 36).addBox(-0.42700F, -0.85705F, -0.93330F, 0.36600F, 0.51850F, 0.20740F);
        p23.addOrReplaceChild("crown_fire_4", b24, PartPose.offsetAndRotation(0.0F, 0.70000F, -0.60000F, 0.0F, -1.53589F, 0.0F));
    }
    private static void add_right_ribs_25(PartDefinition p25) {
        CubeListBuilder b26 = CubeListBuilder.create();
        b26.texOffs(85, 36).addBox(-1.00000F, -0.67500F, -2.50000F, 2.00000F, 1.35000F, 5.00000F);
        p25.addOrReplaceChild("rib0", b26, PartPose.offsetAndRotation(0.0F, -2.00000F, -1.80000F, 0.0F, 0.26180F, -0.20944F));
        CubeListBuilder b27 = CubeListBuilder.create();
        b27.texOffs(101, 36).addBox(-1.55000F, -0.57500F, -0.62500F, 3.10000F, 1.15000F, 1.25000F);
        p25.addOrReplaceChild("tip0", b27, PartPose.offsetAndRotation(1.10000F, -1.50000F, -4.00000F, 0.0F, 0.0F, 0.36652F));
        CubeListBuilder b28 = CubeListBuilder.create();
        b28.texOffs(112, 36).addBox(-1.00000F, -0.67500F, -2.50000F, 2.00000F, 1.35000F, 5.00000F);
        p25.addOrReplaceChild("rib1", b28, PartPose.offsetAndRotation(0.0F, 0.60000F, -1.80000F, 0.0F, 0.26180F, -0.20944F));
        CubeListBuilder b29 = CubeListBuilder.create();
        b29.texOffs(128, 36).addBox(-1.55000F, -0.57500F, -0.62500F, 3.10000F, 1.15000F, 1.25000F);
        p25.addOrReplaceChild("tip1", b29, PartPose.offsetAndRotation(1.10000F, 1.10000F, -4.00000F, 0.0F, 0.0F, 0.36652F));
        CubeListBuilder b30 = CubeListBuilder.create();
        b30.texOffs(139, 36).addBox(-1.00000F, -0.67500F, -2.50000F, 2.00000F, 1.35000F, 5.00000F);
        p25.addOrReplaceChild("rib2", b30, PartPose.offsetAndRotation(0.0F, 3.20000F, -1.80000F, 0.0F, 0.26180F, -0.20944F));
        CubeListBuilder b31 = CubeListBuilder.create();
        b31.texOffs(155, 36).addBox(-1.55000F, -0.57500F, -0.62500F, 3.10000F, 1.15000F, 1.25000F);
        p25.addOrReplaceChild("tip2", b31, PartPose.offsetAndRotation(1.10000F, 3.70000F, -4.00000F, 0.0F, 0.0F, 0.36652F));
    }
    private static void add_right_arm_32(PartDefinition p32) {
        CubeListBuilder b33 = CubeListBuilder.create();
        b33.texOffs(243, 36).addBox(-3.35000F, -0.90000F, -3.00000F, 6.70000F, 1.80000F, 6.00000F);
        p32.addOrReplaceChild("pauldron", b33, PartPose.offsetAndRotation(-0.60000F, -2.20000F, 0.0F, 0.0F, 0.0F, 0.20944F));
        CubeListBuilder b34 = CubeListBuilder.create();
        b34.texOffs(271, 36).addBox(-0.70000F, -2.00000F, -0.75000F, 1.40000F, 4.00000F, 1.50000F);
        p32.addOrReplaceChild("spur0", b34, PartPose.offsetAndRotation(-1.60000F, -3.00000F, 0.90000F, 0.17453F, 0.0F, -0.43633F));
        CubeListBuilder b35 = CubeListBuilder.create();
        b35.texOffs(279, 36).addBox(-0.70000F, -2.50000F, -0.75000F, 1.40000F, 5.00000F, 1.50000F);
        p32.addOrReplaceChild("spur1", b35, PartPose.offsetAndRotation(-3.20000F, -3.30000F, -0.90000F, 0.17453F, 0.0F, -0.61087F));
        CubeListBuilder b36 = CubeListBuilder.create();
        b36.texOffs(287, 36).addBox(-1.40000F, -0.40000F, -1.40000F, 2.80000F, 4.80000F, 2.80000F);
        b36.texOffs(301, 36).addBox(-1.70000F, 3.35000F, -1.70000F, 3.40000F, 2.30000F, 3.40000F);
        PartDefinition p36 = p32.addOrReplaceChild("right_hand", b36, PartPose.offsetAndRotation(0.0F, 6.00000F, -0.30000F, -0.66323F, 0.0F, 0.12217F));
        CubeListBuilder b37 = CubeListBuilder.create();
        b37.texOffs(317, 36).addBox(-0.82500F, -17.00000F, -0.82500F, 1.65000F, 32.00000F, 1.65000F);
        b37.texOffs(326, 36).addBox(-0.95000F, 10.20000F, -0.95000F, 1.90000F, 3.60000F, 1.90000F);
        b37.texOffs(336, 36).addBox(-0.91500F, 10.50000F, -1.07000F, 1.55000F, 2.30000F, 0.40000F);
        b37.texOffs(342, 36).addBox(-0.73500F, 10.60000F, -1.23000F, 0.55000F, 1.40000F, 0.30000F);
        b37.texOffs(346, 36).addBox(-0.95000F, 5.20000F, -0.95000F, 1.90000F, 3.60000F, 1.90000F);
        b37.texOffs(356, 36).addBox(-0.91500F, 5.50000F, -1.07000F, 1.55000F, 2.30000F, 0.40000F);
        b37.texOffs(362, 36).addBox(-0.73500F, 5.60000F, -1.23000F, 0.55000F, 1.40000F, 0.30000F);
        b37.texOffs(366, 36).addBox(-0.95000F, -5.80000F, -0.95000F, 1.90000F, 3.60000F, 1.90000F);
        b37.texOffs(376, 36).addBox(-0.91500F, -5.50000F, -1.07000F, 1.55000F, 2.30000F, 0.40000F);
        b37.texOffs(382, 36).addBox(-0.73500F, -5.40000F, -1.23000F, 0.55000F, 1.40000F, 0.30000F);
        b37.texOffs(386, 36).addBox(-0.95000F, -11.80000F, -0.95000F, 1.90000F, 3.60000F, 1.90000F);
        b37.texOffs(396, 36).addBox(-0.91500F, -11.50000F, -1.07000F, 1.55000F, 2.30000F, 0.40000F);
        b37.texOffs(402, 36).addBox(-0.73500F, -11.40000F, -1.23000F, 0.55000F, 1.40000F, 0.30000F);
        b37.texOffs(406, 36).addBox(-1.20000F, 13.40000F, -1.20000F, 2.40000F, 1.20000F, 2.40000F);
        b37.texOffs(418, 36).addBox(-1.20000F, 6.40000F, -1.20000F, 2.40000F, 1.20000F, 2.40000F);
        b37.texOffs(430, 36).addBox(-1.20000F, 1.40000F, -1.20000F, 2.40000F, 1.20000F, 2.40000F);
        b37.texOffs(442, 36).addBox(-1.20000F, -2.60000F, -1.20000F, 2.40000F, 1.20000F, 2.40000F);
        b37.texOffs(454, 36).addBox(-1.20000F, -11.60000F, -1.20000F, 2.40000F, 1.20000F, 2.40000F);
        b37.texOffs(466, 36).addBox(-1.20000F, -14.60000F, -1.20000F, 2.40000F, 1.20000F, 2.40000F);
        b37.texOffs(478, 36).addBox(-1.20000F, -16.60000F, -1.20000F, 2.40000F, 1.20000F, 2.40000F);
        b37.texOffs(490, 36).addBox(-0.50000F, -19.42500F, -1.67500F, 1.00000F, 0.65000F, 0.35000F);
        PartDefinition p37 = p36.addOrReplaceChild("staff", b37, PartPose.offsetAndRotation(0.0F, 4.60000F, -0.50000F, 0.66323F, 0.0F, -0.41888F));
        CubeListBuilder b38 = CubeListBuilder.create();
        b38.texOffs(495, 36).addBox(-0.90000F, -3.00000F, -1.00000F, 1.80000F, 6.00000F, 2.00000F);
        p37.addOrReplaceChild("fork_-1", b38, PartPose.offsetAndRotation(-2.40000F, -17.00000F, 0.0F, 0.0F, 0.0F, -0.43633F));
        CubeListBuilder b39 = CubeListBuilder.create();
        b39.texOffs(505, 36).addBox(-0.50000F, -1.50000F, -0.75000F, 1.00000F, 3.00000F, 1.50000F);
        p37.addOrReplaceChild("tine_-1", b39, PartPose.offsetAndRotation(-3.70000F, -20.50000F, 0.0F, 0.0F, 0.0F, -0.17453F));
        CubeListBuilder b40 = CubeListBuilder.create();
        b40.texOffs(0, 72).addBox(-0.90000F, -3.00000F, -1.00000F, 1.80000F, 6.00000F, 2.00000F);
        p37.addOrReplaceChild("fork_1", b40, PartPose.offsetAndRotation(2.40000F, -17.00000F, 0.0F, 0.0F, 0.0F, 0.43633F));
        CubeListBuilder b41 = CubeListBuilder.create();
        b41.texOffs(10, 72).addBox(-0.50000F, -1.50000F, -0.75000F, 1.00000F, 3.00000F, 1.50000F);
        p37.addOrReplaceChild("tine_1", b41, PartPose.offsetAndRotation(3.70000F, -20.50000F, 0.0F, 0.0F, 0.0F, 0.17453F));
        CubeListBuilder b42 = CubeListBuilder.create();
        b42.texOffs(17, 72).addBox(-0.33500F, 1.00500F, -0.33500F, 0.67000F, 0.67000F, 0.67000F);
        b42.texOffs(22, 72).addBox(-1.00500F, 0.33500F, -1.00500F, 2.01000F, 0.67000F, 2.01000F);
        b42.texOffs(33, 72).addBox(-1.67500F, -0.33500F, -1.67500F, 3.35000F, 0.67000F, 3.35000F);
        b42.texOffs(49, 72).addBox(-1.00500F, -1.00500F, -1.00500F, 2.01000F, 0.67000F, 2.01000F);
        b42.texOffs(60, 72).addBox(-0.33500F, -1.67500F, -0.33500F, 0.67000F, 0.67000F, 0.67000F);
        p37.addOrReplaceChild("crying_crystal", b42, PartPose.offsetAndRotation(0.0F, -18.60000F, 0.0F, 0.0F, -0.38397F, 0.0F));
        CubeListBuilder b43 = CubeListBuilder.create();
        b43.texOffs(65, 72).addBox(-2.08800F, -1.39200F, -1.39200F, 4.17600F, 1.39200F, 2.78400F);
        b43.texOffs(81, 72).addBox(-2.43600F, -2.63900F, -1.16000F, 4.06000F, 1.33400F, 2.32000F);
        b43.texOffs(96, 72).addBox(-2.43600F, -4.08900F, -0.84100F, 1.50800F, 1.79800F, 1.68200F);
        b43.texOffs(105, 72).addBox(-2.52880F, -4.90100F, -0.58000F, 0.83520F, 0.98600F, 1.16000F);
        b43.texOffs(111, 72).addBox(-0.22620F, -4.03100F, -0.95700F, 1.79800F, 2.49400F, 1.91400F);
        b43.texOffs(121, 72).addBox(0.55100F, -5.38820F, -0.69600F, 1.21800F, 1.68200F, 1.39200F);
        b43.texOffs(129, 72).addBox(0.37700F, -6.22920F, -0.46400F, 0.75400F, 0.92800F, 0.92800F);
        b43.texOffs(135, 72).addBox(-1.30500F, -2.14600F, -1.47320F, 2.61000F, 1.74000F, 0.69600F);
        b43.texOffs(144, 72).addBox(-0.85260F, -2.97540F, -1.58920F, 1.21800F, 1.91400F, 0.69600F);
        b43.texOffs(150, 72).addBox(-0.81200F, -1.62980F, -1.77480F, 0.69600F, 0.98600F, 0.39440F);
        p37.addOrReplaceChild("crystal_flame", b43, PartPose.offsetAndRotation(0.0F, -19.40000F, 0.0F, 0.0F, 0.0F, 0.0F));
    }
    private static void add_left_ribs_44(PartDefinition p44) {
        CubeListBuilder b45 = CubeListBuilder.create();
        b45.texOffs(155, 72).addBox(-1.00000F, -0.67500F, -2.50000F, 2.00000F, 1.35000F, 5.00000F);
        p44.addOrReplaceChild("rib0", b45, PartPose.offsetAndRotation(0.0F, -2.00000F, -1.80000F, 0.0F, -0.26180F, 0.20944F));
        CubeListBuilder b46 = CubeListBuilder.create();
        b46.texOffs(171, 72).addBox(-1.55000F, -0.57500F, -0.62500F, 3.10000F, 1.15000F, 1.25000F);
        p44.addOrReplaceChild("tip0", b46, PartPose.offsetAndRotation(-1.10000F, -1.50000F, -4.00000F, 0.0F, 0.0F, -0.36652F));
        CubeListBuilder b47 = CubeListBuilder.create();
        b47.texOffs(182, 72).addBox(-1.00000F, -0.67500F, -2.50000F, 2.00000F, 1.35000F, 5.00000F);
        p44.addOrReplaceChild("rib1", b47, PartPose.offsetAndRotation(0.0F, 0.60000F, -1.80000F, 0.0F, -0.26180F, 0.20944F));
        CubeListBuilder b48 = CubeListBuilder.create();
        b48.texOffs(198, 72).addBox(-1.55000F, -0.57500F, -0.62500F, 3.10000F, 1.15000F, 1.25000F);
        p44.addOrReplaceChild("tip1", b48, PartPose.offsetAndRotation(-1.10000F, 1.10000F, -4.00000F, 0.0F, 0.0F, -0.36652F));
        CubeListBuilder b49 = CubeListBuilder.create();
        b49.texOffs(209, 72).addBox(-1.00000F, -0.67500F, -2.50000F, 2.00000F, 1.35000F, 5.00000F);
        p44.addOrReplaceChild("rib2", b49, PartPose.offsetAndRotation(0.0F, 3.20000F, -1.80000F, 0.0F, -0.26180F, 0.20944F));
        CubeListBuilder b50 = CubeListBuilder.create();
        b50.texOffs(225, 72).addBox(-1.55000F, -0.57500F, -0.62500F, 3.10000F, 1.15000F, 1.25000F);
        p44.addOrReplaceChild("tip2", b50, PartPose.offsetAndRotation(-1.10000F, 3.70000F, -4.00000F, 0.0F, 0.0F, -0.36652F));
    }
    private static void add_left_arm_51(PartDefinition p51) {
        CubeListBuilder b52 = CubeListBuilder.create();
        b52.texOffs(313, 72).addBox(-3.35000F, -0.90000F, -3.00000F, 6.70000F, 1.80000F, 6.00000F);
        p51.addOrReplaceChild("pauldron", b52, PartPose.offsetAndRotation(0.60000F, -2.20000F, 0.0F, 0.0F, 0.0F, -0.20944F));
        CubeListBuilder b53 = CubeListBuilder.create();
        b53.texOffs(341, 72).addBox(-0.70000F, -2.00000F, -0.75000F, 1.40000F, 4.00000F, 1.50000F);
        p51.addOrReplaceChild("spur0", b53, PartPose.offsetAndRotation(1.60000F, -3.00000F, 0.90000F, 0.17453F, 0.0F, 0.43633F));
        CubeListBuilder b54 = CubeListBuilder.create();
        b54.texOffs(349, 72).addBox(-0.70000F, -2.50000F, -0.75000F, 1.40000F, 5.00000F, 1.50000F);
        p51.addOrReplaceChild("spur1", b54, PartPose.offsetAndRotation(3.20000F, -3.30000F, -0.90000F, 0.17453F, 0.0F, 0.61087F));
        CubeListBuilder b55 = CubeListBuilder.create();
        b55.texOffs(357, 72).addBox(-1.40000F, -0.40000F, -1.40000F, 2.80000F, 4.80000F, 2.80000F);
        b55.texOffs(371, 72).addBox(-1.70000F, 3.35000F, -1.70000F, 3.40000F, 2.30000F, 3.40000F);
        PartDefinition p55 = p51.addOrReplaceChild("left_hand", b55, PartPose.offsetAndRotation(0.0F, 6.00000F, -0.30000F, -0.66323F, 0.0F, -0.12217F));
        CubeListBuilder b56 = CubeListBuilder.create();
        b56.texOffs(387, 72).addBox(-0.88000F, -0.80000F, -0.35000F, 0.50000F, 1.60000F, 0.70000F);
        b56.texOffs(392, 72).addBox(0.38000F, -0.80000F, -0.35000F, 0.50000F, 1.60000F, 0.70000F);
        b56.texOffs(397, 72).addBox(-0.80000F, 0.50000F, -0.35000F, 1.60000F, 0.50000F, 0.70000F);
        b56.texOffs(404, 72).addBox(-0.88000F, 0.60000F, -0.35000F, 0.50000F, 1.60000F, 0.70000F);
        b56.texOffs(409, 72).addBox(0.38000F, 0.60000F, -0.35000F, 0.50000F, 1.60000F, 0.70000F);
        b56.texOffs(414, 72).addBox(-0.80000F, 1.90000F, -0.35000F, 1.60000F, 0.50000F, 0.70000F);
        b56.texOffs(421, 72).addBox(-0.88000F, 2.00000F, -0.35000F, 0.50000F, 1.60000F, 0.70000F);
        b56.texOffs(426, 72).addBox(0.38000F, 2.00000F, -0.35000F, 0.50000F, 1.60000F, 0.70000F);
        b56.texOffs(431, 72).addBox(-0.80000F, 3.30000F, -0.35000F, 1.60000F, 0.50000F, 0.70000F);
        PartDefinition p56 = p55.addOrReplaceChild("chain", b56, PartPose.offsetAndRotation(0.0F, 4.60000F, -0.50000F, 0.66323F, 0.0F, 0.41888F));
        CubeListBuilder b57 = CubeListBuilder.create();
        b57.texOffs(438, 72).addBox(-2.88000F, 3.24000F, -2.88000F, 5.76000F, 0.72000F, 5.76000F);
        b57.texOffs(464, 72).addBox(-3.60000F, 2.16000F, -3.60000F, 7.20000F, 1.44000F, 7.20000F);
        b57.texOffs(0, 85).addBox(-3.60000F, -3.60000F, -3.60000F, 7.20000F, 1.44000F, 7.20000F);
        b57.texOffs(31, 85).addBox(-2.52000F, -4.24800F, -2.52000F, 5.04000F, 0.72000F, 5.04000F);
        b57.texOffs(54, 85).addBox(-1.80000F, -4.89600F, -1.80000F, 3.60000F, 0.72000F, 3.60000F);
        b57.texOffs(71, 85).addBox(-3.47400F, -2.37600F, 2.28600F, 1.18800F, 1.00800F, 1.18800F);
        b57.texOffs(78, 85).addBox(-3.47400F, -2.37600F, -3.47400F, 1.18800F, 1.00800F, 1.18800F);
        b57.texOffs(85, 85).addBox(2.28600F, -2.37600F, 2.28600F, 1.18800F, 1.00800F, 1.18800F);
        b57.texOffs(92, 85).addBox(2.28600F, -2.37600F, -3.47400F, 1.18800F, 1.00800F, 1.18800F);
        b57.texOffs(99, 85).addBox(-3.07800F, 1.65600F, -3.21840F, 0.39600F, 1.44000F, 0.27360F);
        b57.texOffs(103, 85).addBox(2.68200F, 1.65600F, -3.21840F, 0.39600F, 1.44000F, 0.27360F);
        b57.texOffs(107, 85).addBox(-1.36800F, -6.04800F, -0.28800F, 0.57600F, 1.44000F, 0.57600F);
        b57.texOffs(112, 85).addBox(0.79200F, -6.04800F, -0.28800F, 0.57600F, 1.44000F, 0.57600F);
        b57.texOffs(117, 85).addBox(-1.36800F, -6.40800F, -0.28800F, 2.73600F, 0.57600F, 0.57600F);
        PartDefinition p57 = p56.addOrReplaceChild("hand_lantern", b57, PartPose.offsetAndRotation(0.0F, 10.10000F, 0.0F, 0.0F, 0.0F, 0.0F));
        CubeListBuilder b58 = CubeListBuilder.create();
        b58.texOffs(126, 85).addBox(-0.43200F, -2.88000F, -0.43200F, 0.86400F, 5.76000F, 0.86400F);
        p57.addOrReplaceChild("post_-1_-1", b58, PartPose.offsetAndRotation(-2.80800F, 0.0F, 2.80800F, -0.10472F, 0.0F, -0.10472F));
        CubeListBuilder b59 = CubeListBuilder.create();
        b59.texOffs(132, 85).addBox(-0.43200F, -2.88000F, -0.43200F, 0.86400F, 5.76000F, 0.86400F);
        p57.addOrReplaceChild("post_-1_1", b59, PartPose.offsetAndRotation(-2.80800F, 0.0F, -2.80800F, 0.10472F, 0.0F, -0.10472F));
        CubeListBuilder b60 = CubeListBuilder.create();
        b60.texOffs(138, 85).addBox(-0.43200F, -2.88000F, -0.43200F, 0.86400F, 5.76000F, 0.86400F);
        p57.addOrReplaceChild("post_1_-1", b60, PartPose.offsetAndRotation(2.80800F, 0.0F, 2.80800F, -0.10472F, 0.0F, 0.10472F));
        CubeListBuilder b61 = CubeListBuilder.create();
        b61.texOffs(144, 85).addBox(-0.43200F, -2.88000F, -0.43200F, 0.86400F, 5.76000F, 0.86400F);
        p57.addOrReplaceChild("post_1_1", b61, PartPose.offsetAndRotation(2.80800F, 0.0F, -2.80800F, 0.10472F, 0.0F, 0.10472F));
        CubeListBuilder b62 = CubeListBuilder.create();
        b62.texOffs(150, 85).addBox(-1.49040F, -0.99360F, -0.99360F, 2.98080F, 0.99360F, 1.98720F);
        b62.texOffs(162, 85).addBox(-1.73880F, -1.88370F, -0.82800F, 2.89800F, 0.95220F, 1.65600F);
        b62.texOffs(174, 85).addBox(-1.73880F, -2.91870F, -0.60030F, 1.07640F, 1.28340F, 1.20060F);
        b62.texOffs(181, 85).addBox(-1.80504F, -3.49830F, -0.41400F, 0.59616F, 0.70380F, 0.82800F);
        b62.texOffs(186, 85).addBox(-0.16146F, -2.87730F, -0.68310F, 1.28340F, 1.78020F, 1.36620F);
        b62.texOffs(194, 85).addBox(0.39330F, -3.84606F, -0.49680F, 0.86940F, 1.20060F, 0.99360F);
        b62.texOffs(200, 85).addBox(0.26910F, -4.44636F, -0.33120F, 0.53820F, 0.66240F, 0.66240F);
        b62.texOffs(205, 85).addBox(-0.93150F, -1.53180F, -1.05156F, 1.86300F, 1.24200F, 0.49680F);
        b62.texOffs(212, 85).addBox(-0.60858F, -2.12382F, -1.13436F, 0.86940F, 1.36620F, 0.49680F);
        b62.texOffs(217, 85).addBox(-0.57960F, -1.16334F, -1.26684F, 0.49680F, 0.70380F, 0.28152F);
        p57.addOrReplaceChild("wick", b62, PartPose.offsetAndRotation(0.0F, 2.16000F, 0.0F, 0.0F, 0.0F, 0.0F));
        CubeListBuilder b63 = CubeListBuilder.create();
        b63.texOffs(221, 85).addBox(-1.00800F, -0.25200F, -0.30600F, 2.01600F, 0.50400F, 0.61200F);
        p57.addOrReplaceChild("guard_-1_-1", b63, PartPose.offsetAndRotation(-2.41200F, 1.80000F, -2.88000F, 0.0F, 0.0F, -0.55851F));
        CubeListBuilder b64 = CubeListBuilder.create();
        b64.texOffs(229, 85).addBox(-1.00800F, -0.25200F, -0.30600F, 2.01600F, 0.50400F, 0.61200F);
        p57.addOrReplaceChild("guard_-1_1", b64, PartPose.offsetAndRotation(-2.41200F, -1.80000F, -2.88000F, 0.0F, 0.0F, 0.55851F));
        CubeListBuilder b65 = CubeListBuilder.create();
        b65.texOffs(237, 85).addBox(-1.00800F, -0.25200F, -0.30600F, 2.01600F, 0.50400F, 0.61200F);
        p57.addOrReplaceChild("guard_1_-1", b65, PartPose.offsetAndRotation(2.41200F, 1.80000F, -2.88000F, 0.0F, 0.0F, 0.55851F));
        CubeListBuilder b66 = CubeListBuilder.create();
        b66.texOffs(245, 85).addBox(-1.00800F, -0.25200F, -0.30600F, 2.01600F, 0.50400F, 0.61200F);
        p57.addOrReplaceChild("guard_1_1", b66, PartPose.offsetAndRotation(2.41200F, -1.80000F, -2.88000F, 0.0F, 0.0F, -0.55851F));
    }
    private static void add_vestment_0_67(PartDefinition p67) {
        CubeListBuilder b68 = CubeListBuilder.create();
        b68.texOffs(295, 85).addBox(-0.97200F, -0.64800F, -0.64800F, 1.94400F, 0.64800F, 1.29600F);
        b68.texOffs(304, 85).addBox(-1.13400F, -1.22850F, -0.54000F, 1.89000F, 0.62100F, 1.08000F);
        b68.texOffs(312, 85).addBox(-1.13400F, -1.90350F, -0.39150F, 0.70200F, 0.83700F, 0.78300F);
        b68.texOffs(317, 85).addBox(-1.17720F, -2.28150F, -0.27000F, 0.38880F, 0.45900F, 0.54000F);
        b68.texOffs(321, 85).addBox(-0.10530F, -1.87650F, -0.44550F, 0.83700F, 1.16100F, 0.89100F);
        b68.texOffs(327, 85).addBox(0.25650F, -2.50830F, -0.32400F, 0.56700F, 0.78300F, 0.64800F);
        b68.texOffs(332, 85).addBox(0.17550F, -2.89980F, -0.21600F, 0.35100F, 0.43200F, 0.43200F);
        b68.texOffs(336, 85).addBox(-0.60750F, -0.99900F, -0.68580F, 1.21500F, 0.81000F, 0.32400F);
        b68.texOffs(342, 85).addBox(-0.39690F, -1.38510F, -0.73980F, 0.56700F, 0.89100F, 0.32400F);
        b68.texOffs(346, 85).addBox(-0.37800F, -0.75870F, -0.82620F, 0.32400F, 0.45900F, 0.18360F);
        p67.addOrReplaceChild("hem_fire_0", b68, PartPose.offsetAndRotation(0.35000F, 12.90000F, -1.30000F, 0.0F, 0.0F, 0.0F));
    }
    private static void add_vestment_2_70(PartDefinition p70) {
        CubeListBuilder b71 = CubeListBuilder.create();
        b71.texOffs(430, 85).addBox(-0.97200F, -0.64800F, -0.64800F, 1.94400F, 0.64800F, 1.29600F);
        b71.texOffs(439, 85).addBox(-1.13400F, -1.22850F, -0.54000F, 1.89000F, 0.62100F, 1.08000F);
        b71.texOffs(447, 85).addBox(-1.13400F, -1.90350F, -0.39150F, 0.70200F, 0.83700F, 0.78300F);
        b71.texOffs(452, 85).addBox(-1.17720F, -2.28150F, -0.27000F, 0.38880F, 0.45900F, 0.54000F);
        b71.texOffs(456, 85).addBox(-0.10530F, -1.87650F, -0.44550F, 0.83700F, 1.16100F, 0.89100F);
        b71.texOffs(462, 85).addBox(0.25650F, -2.50830F, -0.32400F, 0.56700F, 0.78300F, 0.64800F);
        b71.texOffs(467, 85).addBox(0.17550F, -2.89980F, -0.21600F, 0.35100F, 0.43200F, 0.43200F);
        b71.texOffs(471, 85).addBox(-0.60750F, -0.99900F, -0.68580F, 1.21500F, 0.81000F, 0.32400F);
        b71.texOffs(477, 85).addBox(-0.39690F, -1.38510F, -0.73980F, 0.56700F, 0.89100F, 0.32400F);
        b71.texOffs(481, 85).addBox(-0.37800F, -0.75870F, -0.82620F, 0.32400F, 0.45900F, 0.18360F);
        p70.addOrReplaceChild("hem_fire_2", b71, PartPose.offsetAndRotation(0.35000F, 12.90000F, -1.30000F, 0.0F, -0.27925F, 0.0F));
    }
    private static void add_vestment_4_73(PartDefinition p73) {
        CubeListBuilder b74 = CubeListBuilder.create();
        b74.texOffs(54, 106).addBox(-0.97200F, -0.64800F, -0.64800F, 1.94400F, 0.64800F, 1.29600F);
        b74.texOffs(63, 106).addBox(-1.13400F, -1.22850F, -0.54000F, 1.89000F, 0.62100F, 1.08000F);
        b74.texOffs(71, 106).addBox(-1.13400F, -1.90350F, -0.39150F, 0.70200F, 0.83700F, 0.78300F);
        b74.texOffs(76, 106).addBox(-1.17720F, -2.28150F, -0.27000F, 0.38880F, 0.45900F, 0.54000F);
        b74.texOffs(80, 106).addBox(-0.10530F, -1.87650F, -0.44550F, 0.83700F, 1.16100F, 0.89100F);
        b74.texOffs(86, 106).addBox(0.25650F, -2.50830F, -0.32400F, 0.56700F, 0.78300F, 0.64800F);
        b74.texOffs(91, 106).addBox(0.17550F, -2.89980F, -0.21600F, 0.35100F, 0.43200F, 0.43200F);
        b74.texOffs(95, 106).addBox(-0.60750F, -0.99900F, -0.68580F, 1.21500F, 0.81000F, 0.32400F);
        b74.texOffs(101, 106).addBox(-0.39690F, -1.38510F, -0.73980F, 0.56700F, 0.89100F, 0.32400F);
        b74.texOffs(105, 106).addBox(-0.37800F, -0.75870F, -0.82620F, 0.32400F, 0.45900F, 0.18360F);
        p73.addOrReplaceChild("hem_fire_4", b74, PartPose.offsetAndRotation(0.35000F, 15.90000F, -1.30000F, 0.0F, -0.55851F, 0.0F));
    }
    private static void add_vestment_6_76(PartDefinition p76) {
        CubeListBuilder b77 = CubeListBuilder.create();
        b77.texOffs(189, 106).addBox(-0.97200F, -0.64800F, -0.64800F, 1.94400F, 0.64800F, 1.29600F);
        b77.texOffs(198, 106).addBox(-1.13400F, -1.22850F, -0.54000F, 1.89000F, 0.62100F, 1.08000F);
        b77.texOffs(206, 106).addBox(-1.13400F, -1.90350F, -0.39150F, 0.70200F, 0.83700F, 0.78300F);
        b77.texOffs(211, 106).addBox(-1.17720F, -2.28150F, -0.27000F, 0.38880F, 0.45900F, 0.54000F);
        b77.texOffs(215, 106).addBox(-0.10530F, -1.87650F, -0.44550F, 0.83700F, 1.16100F, 0.89100F);
        b77.texOffs(221, 106).addBox(0.25650F, -2.50830F, -0.32400F, 0.56700F, 0.78300F, 0.64800F);
        b77.texOffs(226, 106).addBox(0.17550F, -2.89980F, -0.21600F, 0.35100F, 0.43200F, 0.43200F);
        b77.texOffs(230, 106).addBox(-0.60750F, -0.99900F, -0.68580F, 1.21500F, 0.81000F, 0.32400F);
        b77.texOffs(236, 106).addBox(-0.39690F, -1.38510F, -0.73980F, 0.56700F, 0.89100F, 0.32400F);
        b77.texOffs(240, 106).addBox(-0.37800F, -0.75870F, -0.82620F, 0.32400F, 0.45900F, 0.18360F);
        p76.addOrReplaceChild("hem_fire_6", b77, PartPose.offsetAndRotation(0.35000F, 16.90000F, -1.30000F, 0.0F, -0.83776F, 0.0F));
    }
    private static void add_vestment_8_79(PartDefinition p79) {
        CubeListBuilder b80 = CubeListBuilder.create();
        b80.texOffs(324, 106).addBox(-0.97200F, -0.64800F, -0.64800F, 1.94400F, 0.64800F, 1.29600F);
        b80.texOffs(333, 106).addBox(-1.13400F, -1.22850F, -0.54000F, 1.89000F, 0.62100F, 1.08000F);
        b80.texOffs(341, 106).addBox(-1.13400F, -1.90350F, -0.39150F, 0.70200F, 0.83700F, 0.78300F);
        b80.texOffs(346, 106).addBox(-1.17720F, -2.28150F, -0.27000F, 0.38880F, 0.45900F, 0.54000F);
        b80.texOffs(350, 106).addBox(-0.10530F, -1.87650F, -0.44550F, 0.83700F, 1.16100F, 0.89100F);
        b80.texOffs(356, 106).addBox(0.25650F, -2.50830F, -0.32400F, 0.56700F, 0.78300F, 0.64800F);
        b80.texOffs(361, 106).addBox(0.17550F, -2.89980F, -0.21600F, 0.35100F, 0.43200F, 0.43200F);
        b80.texOffs(365, 106).addBox(-0.60750F, -0.99900F, -0.68580F, 1.21500F, 0.81000F, 0.32400F);
        b80.texOffs(371, 106).addBox(-0.39690F, -1.38510F, -0.73980F, 0.56700F, 0.89100F, 0.32400F);
        b80.texOffs(375, 106).addBox(-0.37800F, -0.75870F, -0.82620F, 0.32400F, 0.45900F, 0.18360F);
        p79.addOrReplaceChild("hem_fire_8", b80, PartPose.offsetAndRotation(0.35000F, 12.90000F, -1.30000F, 0.0F, -1.11701F, 0.0F));
    }
    private static void add_vestment_10_82(PartDefinition p82) {
        CubeListBuilder b83 = CubeListBuilder.create();
        b83.texOffs(459, 106).addBox(-0.97200F, -0.64800F, -0.64800F, 1.94400F, 0.64800F, 1.29600F);
        b83.texOffs(468, 106).addBox(-1.13400F, -1.22850F, -0.54000F, 1.89000F, 0.62100F, 1.08000F);
        b83.texOffs(476, 106).addBox(-1.13400F, -1.90350F, -0.39150F, 0.70200F, 0.83700F, 0.78300F);
        b83.texOffs(481, 106).addBox(-1.17720F, -2.28150F, -0.27000F, 0.38880F, 0.45900F, 0.54000F);
        b83.texOffs(485, 106).addBox(-0.10530F, -1.87650F, -0.44550F, 0.83700F, 1.16100F, 0.89100F);
        b83.texOffs(491, 106).addBox(0.25650F, -2.50830F, -0.32400F, 0.56700F, 0.78300F, 0.64800F);
        b83.texOffs(496, 106).addBox(0.17550F, -2.89980F, -0.21600F, 0.35100F, 0.43200F, 0.43200F);
        b83.texOffs(500, 106).addBox(-0.60750F, -0.99900F, -0.68580F, 1.21500F, 0.81000F, 0.32400F);
        b83.texOffs(506, 106).addBox(-0.39690F, -1.38510F, -0.73980F, 0.56700F, 0.89100F, 0.32400F);
        b83.texOffs(0, 126).addBox(-0.37800F, -0.75870F, -0.82620F, 0.32400F, 0.45900F, 0.18360F);
        p82.addOrReplaceChild("hem_fire_10", b83, PartPose.offsetAndRotation(0.35000F, 14.90000F, -1.30000F, 0.0F, -1.39626F, 0.0F));
    }
    private static void add_carapace_84(PartDefinition p84) {
        CubeListBuilder b85 = CubeListBuilder.create();
        b85.texOffs(4, 126).addBox(-1.65000F, -2.40000F, -0.25000F, 3.30000F, 4.80000F, 0.50000F);
        b85.texOffs(14, 126).addBox(-1.60000F, -2.54000F, -0.55000F, 3.20000F, 0.48000F, 0.50000F);
        b85.texOffs(24, 126).addBox(-3.40000F, -2.81000F, -0.42500F, 6.80000F, 0.46000F, 0.65000F);
        b85.texOffs(41, 126).addBox(-2.90000F, -2.92000F, -0.55000F, 2.80000F, 0.46000F, 0.54000F);
        b85.texOffs(50, 126).addBox(0.32000F, -1.70000F, -0.52500F, 0.52000F, 1.60000F, 0.45000F);
        p84.addOrReplaceChild("ward_0", b85, PartPose.offsetAndRotation(0.0F, -3.00000F, -7.10000F, 0.0F, 0.0F, -0.20944F));
        CubeListBuilder b86 = CubeListBuilder.create();
        b86.texOffs(54, 126).addBox(-1.65000F, -2.40000F, -0.25000F, 3.30000F, 4.80000F, 0.50000F);
        b86.texOffs(64, 126).addBox(-1.60000F, -2.54000F, -0.55000F, 3.20000F, 0.48000F, 0.50000F);
        b86.texOffs(74, 126).addBox(-3.40000F, -2.81000F, -0.42500F, 6.80000F, 0.46000F, 0.65000F);
        b86.texOffs(91, 126).addBox(-2.90000F, -2.92000F, -0.55000F, 2.80000F, 0.46000F, 0.54000F);
        b86.texOffs(100, 126).addBox(0.32000F, -1.70000F, -0.52500F, 0.52000F, 1.60000F, 0.45000F);
        p84.addOrReplaceChild("ward_1", b86, PartPose.offsetAndRotation(7.52062F, -2.53209F, -5.43892F, 0.0F, -0.69813F, 0.20944F));
        CubeListBuilder b87 = CubeListBuilder.create();
        b87.texOffs(104, 126).addBox(-1.65000F, -2.40000F, -0.25000F, 3.30000F, 4.80000F, 0.50000F);
        b87.texOffs(114, 126).addBox(-1.60000F, -2.54000F, -0.55000F, 3.20000F, 0.48000F, 0.50000F);
        b87.texOffs(124, 126).addBox(-3.40000F, -2.81000F, -0.42500F, 6.80000F, 0.46000F, 0.65000F);
        b87.texOffs(141, 126).addBox(-2.90000F, -2.92000F, -0.55000F, 2.80000F, 0.46000F, 0.54000F);
        b87.texOffs(150, 126).addBox(0.32000F, -1.70000F, -0.52500F, 0.52000F, 1.60000F, 0.45000F);
        p84.addOrReplaceChild("ward_2", b87, PartPose.offsetAndRotation(11.52225F, -1.34730F, -1.23290F, 0.0F, -1.39626F, -0.20944F));
        CubeListBuilder b88 = CubeListBuilder.create();
        b88.texOffs(154, 126).addBox(-1.65000F, -2.40000F, -0.25000F, 3.30000F, 4.80000F, 0.50000F);
        b88.texOffs(164, 126).addBox(-1.60000F, -2.54000F, -0.55000F, 3.20000F, 0.48000F, 0.50000F);
        b88.texOffs(174, 126).addBox(-3.40000F, -2.81000F, -0.42500F, 6.80000F, 0.46000F, 0.65000F);
        b88.texOffs(191, 126).addBox(-2.90000F, -2.92000F, -0.55000F, 2.80000F, 0.46000F, 0.54000F);
        b88.texOffs(200, 126).addBox(0.32000F, -1.70000F, -0.52500F, 0.52000F, 1.60000F, 0.45000F);
        p84.addOrReplaceChild("ward_3", b88, PartPose.offsetAndRotation(10.13250F, 0.0F, 3.55000F, 0.0F, -2.09440F, 0.20944F));
        CubeListBuilder b89 = CubeListBuilder.create();
        b89.texOffs(204, 126).addBox(-1.65000F, -2.40000F, -0.25000F, 3.30000F, 4.80000F, 0.50000F);
        b89.texOffs(214, 126).addBox(-1.60000F, -2.54000F, -0.55000F, 3.20000F, 0.48000F, 0.50000F);
        b89.texOffs(224, 126).addBox(-3.40000F, -2.81000F, -0.42500F, 6.80000F, 0.46000F, 0.65000F);
        b89.texOffs(241, 126).addBox(-2.90000F, -2.92000F, -0.55000F, 2.80000F, 0.46000F, 0.54000F);
        b89.texOffs(250, 126).addBox(0.32000F, -1.70000F, -0.52500F, 0.52000F, 1.60000F, 0.45000F);
        p84.addOrReplaceChild("ward_4", b89, PartPose.offsetAndRotation(4.00164F, 0.87939F, 6.67182F, 0.0F, -2.79253F, -0.20944F));
        CubeListBuilder b90 = CubeListBuilder.create();
        b90.texOffs(254, 126).addBox(-1.65000F, -2.40000F, -0.25000F, 3.30000F, 4.80000F, 0.50000F);
        b90.texOffs(264, 126).addBox(-1.60000F, -2.54000F, -0.55000F, 3.20000F, 0.48000F, 0.50000F);
        b90.texOffs(274, 126).addBox(-3.40000F, -2.81000F, -0.42500F, 6.80000F, 0.46000F, 0.65000F);
        b90.texOffs(291, 126).addBox(-2.90000F, -2.92000F, -0.55000F, 2.80000F, 0.46000F, 0.54000F);
        b90.texOffs(300, 126).addBox(0.32000F, -1.70000F, -0.52500F, 0.52000F, 1.60000F, 0.45000F);
        p84.addOrReplaceChild("ward_5", b90, PartPose.offsetAndRotation(-4.00164F, 0.87939F, 6.67182F, 0.0F, -3.49066F, 0.20944F));
        CubeListBuilder b91 = CubeListBuilder.create();
        b91.texOffs(304, 126).addBox(-1.65000F, -2.40000F, -0.25000F, 3.30000F, 4.80000F, 0.50000F);
        b91.texOffs(314, 126).addBox(-1.60000F, -2.54000F, -0.55000F, 3.20000F, 0.48000F, 0.50000F);
        b91.texOffs(324, 126).addBox(-3.40000F, -2.81000F, -0.42500F, 6.80000F, 0.46000F, 0.65000F);
        b91.texOffs(341, 126).addBox(-2.90000F, -2.92000F, -0.55000F, 2.80000F, 0.46000F, 0.54000F);
        b91.texOffs(350, 126).addBox(0.32000F, -1.70000F, -0.52500F, 0.52000F, 1.60000F, 0.45000F);
        p84.addOrReplaceChild("ward_6", b91, PartPose.offsetAndRotation(-10.13250F, 0.0F, 3.55000F, 0.0F, -4.18879F, -0.20944F));
        CubeListBuilder b92 = CubeListBuilder.create();
        b92.texOffs(354, 126).addBox(-1.65000F, -2.40000F, -0.25000F, 3.30000F, 4.80000F, 0.50000F);
        b92.texOffs(364, 126).addBox(-1.60000F, -2.54000F, -0.55000F, 3.20000F, 0.48000F, 0.50000F);
        b92.texOffs(374, 126).addBox(-3.40000F, -2.81000F, -0.42500F, 6.80000F, 0.46000F, 0.65000F);
        b92.texOffs(391, 126).addBox(-2.90000F, -2.92000F, -0.55000F, 2.80000F, 0.46000F, 0.54000F);
        b92.texOffs(400, 126).addBox(0.32000F, -1.70000F, -0.52500F, 0.52000F, 1.60000F, 0.45000F);
        p84.addOrReplaceChild("ward_7", b92, PartPose.offsetAndRotation(-11.52225F, -1.34730F, -1.23290F, 0.0F, -4.88692F, 0.20944F));
        CubeListBuilder b93 = CubeListBuilder.create();
        b93.texOffs(404, 126).addBox(-1.65000F, -2.40000F, -0.25000F, 3.30000F, 4.80000F, 0.50000F);
        b93.texOffs(414, 126).addBox(-1.60000F, -2.54000F, -0.55000F, 3.20000F, 0.48000F, 0.50000F);
        b93.texOffs(424, 126).addBox(-3.40000F, -2.81000F, -0.42500F, 6.80000F, 0.46000F, 0.65000F);
        b93.texOffs(441, 126).addBox(-2.90000F, -2.92000F, -0.55000F, 2.80000F, 0.46000F, 0.54000F);
        b93.texOffs(450, 126).addBox(0.32000F, -1.70000F, -0.52500F, 0.52000F, 1.60000F, 0.45000F);
        p84.addOrReplaceChild("ward_8", b93, PartPose.offsetAndRotation(-7.52062F, -2.53209F, -5.43892F, 0.0F, -5.58505F, -0.20944F));
    }

    @Override
    public ModelPart root() {
        return this.root;
    }

    @Override
    public void setupAnim(SoulSovereignEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        this.root().getAllParts().forEach(ModelPart::resetPose);

        // Idle spectral hover bob + rotating chest Soul Fire core + gentle head tracking
        float bob = Mth.sin(ageInTicks * 0.11F) * 1.4F;
        this.part_mantle.y += bob;
        this.part_heart.yRot += ageInTicks * 0.08F;
        this.part_hood.yRot += Mth.clamp(netHeadYaw, -40.0F, 40.0F) * (Mth.PI / 180.0F) * 0.55F;
        this.part_hood.xRot += Mth.clamp(headPitch, -25.0F, 25.0F) * (Mth.PI / 180.0F) * 0.45F;

        // Clean silhouette separation + subtle living idle arm sway & hover lean
        float armSway = Mth.sin(ageInTicks * 0.09F) * 0.07F;
        this.part_right_arm.x -= 1.25F;
        this.part_right_arm.zRot += 0.12F;
        this.part_right_arm.xRot += armSway;
        this.part_left_arm.xRot -= armSway;
        this.part_staff.zRot -= 0.20F;
        float horizSpeed = (float) entity.getDeltaMovement().horizontalDistance();
        this.part_mantle.xRot += Mth.clamp(horizSpeed * 0.45F, 0.0F, 0.14F);

        // Subtle orbiting Soul Carapace ring rotation when intact
        boolean intact = entity.isCarapaceIntact() && !entity.isExposed();
        this.part_carapace.visible = intact || entity.getExposedTicks() > 110;
        if (intact) {
            this.part_carapace.yRot += ageInTicks * 0.045F;
        }

        // Smooth Exposed Stagger pose (6.5s vulnerability window — slumped & trembling, unmistakably staggered)
        float exposedWeight = entity.getExposedBlend(ageInTicks - entity.tickCount);
        this.part_exposed_plume.visible = exposedWeight > 0.15F;
        applyPose_exposed(exposedWeight);
        if (exposedWeight > 0.15F) {
            this.part_exposed_plume.yRot -= ageInTicks * 0.22F;
            float shudder = Mth.sin(ageInTicks * 1.45F) * 0.045F * exposedWeight;
            this.part_mantle.zRot += shudder;
            this.part_hood.yRot += shudder * 1.3F;
        }

        // Combat action key poses
        int action = entity.getAction();
        float t = entity.getActionTicks();
        switch (action) {
            case SoulSovereignEntity.ACTION_SWEEP -> {
                float w = t < 12.0F ? Mth.clamp(t / 10.0F, 0.0F, 1.0F) : Mth.clamp(1.0F - (t - 12.0F) / 6.0F, 0.0F, 1.0F);
                applyPose_sweep(w);
                if (t >= 11.0F) {
                    this.part_right_arm.yRot += 1.35F * Mth.clamp((t - 11.0F) / 5.0F, 0.0F, 1.0F);
                }
            }
            case SoulSovereignEntity.ACTION_VOLLEY -> {
                float w = Mth.sin(Mth.clamp(t / 32.0F, 0.0F, 1.0F) * Mth.PI);
                applyPose_volley(w);
            }
            case SoulSovereignEntity.ACTION_MIRROR_CAST -> {
                float w = Mth.clamp(t / 10.0F, 0.0F, 1.0F);
                applyPose_chant(w);
                this.part_heart.yRot += ageInTicks * 0.22F;
            }
            case SoulSovereignEntity.ACTION_SOUL_STEP -> {
                float w = Mth.sin(Mth.clamp(t / 16.0F, 0.0F, 1.0F) * Mth.PI);
                applyPose_step(w);
            }
            case SoulSovereignEntity.ACTION_SIGILS -> {
                float w = Mth.sin(Mth.clamp(t / 24.0F, 0.0F, 1.0F) * Mth.PI);
                applyPose_sigil(w);
            }
            case SoulSovereignEntity.ACTION_SUMMON, SoulSovereignEntity.ACTION_LANTERN, SoulSovereignEntity.ACTION_MINION_SUMMON -> {
                float w = Mth.sin(Mth.clamp(t / 22.0F, 0.0F, 1.0F) * Mth.PI);
                applyPose_nova(w);
            }
            default -> {}
        }
    }

    private void applyPose_exposed(float weight) {
        if (weight <= 0.001F) return;
        // Slump lower, hunch torso & head forward, droop both weapons limp, flare ribcage wide open!
        this.part_mantle.y += 4.50000F * weight;
        this.part_mantle.xRot += 0.42000F * weight;
        this.part_mantle.zRot += 0.08000F * weight;
        this.part_hood.xRot += 0.56000F * weight;
        this.part_staff.xRot += 0.52000F * weight;
        this.part_staff.zRot += 0.16000F * weight;
        this.part_heart.z += -3.20000F * weight;
        this.part_right_arm.xRot += 0.55000F * weight;
        this.part_right_arm.zRot += 0.08000F * weight;
        this.part_left_arm.xRot += 0.52000F * weight;
        this.part_left_arm.zRot += -0.08000F * weight;
        this.part_right_ribs.yRot += 0.62000F * weight;
        this.part_right_ribs.zRot += 0.38000F * weight;
        this.part_left_ribs.yRot += -0.62000F * weight;
        this.part_left_ribs.zRot += -0.38000F * weight;
        this.part_ward_0.xRot += 0.61087F * weight;
        this.part_ward_0.yRot += -0.38397F * weight;
        this.part_ward_0.zRot += -0.83776F * weight;
        this.part_ward_0.y += -3.00000F * weight;
        this.part_ward_0.z += -6.00000F * weight;
        this.part_ward_1.xRot += 0.61087F * weight;
        this.part_ward_1.yRot += -0.38397F * weight;
        this.part_ward_1.zRot += -0.83776F * weight;
        this.part_ward_1.x += 4.49951F * weight;
        this.part_ward_1.y += -0.52094F * weight;
        this.part_ward_1.z += -4.59627F * weight;
        this.part_ward_2.xRot += 0.61087F * weight;
        this.part_ward_2.yRot += -0.38397F * weight;
        this.part_ward_2.zRot += -0.83776F * weight;
        this.part_ward_2.x += 6.89365F * weight;
        this.part_ward_2.y += 2.81908F * weight;
        this.part_ward_2.z += -1.04189F * weight;
        this.part_ward_3.xRot += 0.61087F * weight;
        this.part_ward_3.yRot += -0.38397F * weight;
        this.part_ward_3.zRot += -0.83776F * weight;
        this.part_ward_3.x += 6.06218F * weight;
        this.part_ward_3.y += 1.50000F * weight;
        this.part_ward_3.z += 3.00000F * weight;
        this.part_ward_4.xRot += 0.61087F * weight;
        this.part_ward_4.yRot += -0.38397F * weight;
        this.part_ward_4.zRot += -0.83776F * weight;
        this.part_ward_4.x += 2.39414F * weight;
        this.part_ward_4.y += -2.29813F * weight;
        this.part_ward_4.z += 5.63816F * weight;
        this.part_ward_5.xRot += 0.61087F * weight;
        this.part_ward_5.yRot += -0.38397F * weight;
        this.part_ward_5.zRot += -0.83776F * weight;
        this.part_ward_5.x += -2.39414F * weight;
        this.part_ward_5.y += -2.29813F * weight;
        this.part_ward_5.z += 5.63816F * weight;
        this.part_ward_6.xRot += 0.61087F * weight;
        this.part_ward_6.yRot += -0.38397F * weight;
        this.part_ward_6.zRot += -0.83776F * weight;
        this.part_ward_6.x += -6.06218F * weight;
        this.part_ward_6.y += 1.50000F * weight;
        this.part_ward_6.z += 3.00000F * weight;
        this.part_ward_7.xRot += 0.61087F * weight;
        this.part_ward_7.yRot += -0.38397F * weight;
        this.part_ward_7.zRot += -0.83776F * weight;
        this.part_ward_7.x += -6.89365F * weight;
        this.part_ward_7.y += 2.81908F * weight;
        this.part_ward_7.z += -1.04189F * weight;
        this.part_ward_8.xRot += 0.61087F * weight;
        this.part_ward_8.yRot += -0.38397F * weight;
        this.part_ward_8.zRot += -0.83776F * weight;
        this.part_ward_8.x += -4.49951F * weight;
        this.part_ward_8.y += -0.52094F * weight;
        this.part_ward_8.z += -4.59627F * weight;
    }
    private void applyPose_sweep(float weight) {
        if (weight <= 0.001F) return;
        this.part_right_arm.yRot += -0.34907F * weight;
        this.part_right_arm.zRot += 1.18682F * weight;
        this.part_staff.zRot += 0.90757F * weight;
        this.part_mantle.yRot += -0.38397F * weight;
    }
    private void applyPose_volley(float weight) {
        if (weight <= 0.001F) return;
        this.part_left_arm.xRot += -0.78540F * weight;
        this.part_left_arm.zRot += -0.31416F * weight;
    }
    private void applyPose_chant(float weight) {
        if (weight <= 0.001F) return;
        this.part_right_arm.xRot += -2.18166F * weight;
        this.part_right_arm.zRot += 0.34907F * weight;
        this.part_staff.xRot += 2.09440F * weight;
    }
    private void applyPose_step(float weight) {
        if (weight <= 0.001F) return;
        this.part_mantle.yRot += 0.34907F * weight;
        this.part_mantle.zRot += 0.15708F * weight;
    }
    private void applyPose_sigil(float weight) {
        if (weight <= 0.001F) return;
        this.part_left_arm.xRot += -1.11701F * weight;
        this.part_left_arm.zRot += -0.34907F * weight;
    }
    private void applyPose_nova(float weight) {
        if (weight <= 0.001F) return;
        this.part_left_arm.xRot += -1.18682F * weight;
        this.part_left_arm.zRot += -0.43633F * weight;
    }
}
