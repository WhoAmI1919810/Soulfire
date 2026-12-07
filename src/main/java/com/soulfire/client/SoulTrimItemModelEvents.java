package com.soulfire.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.soulfire.SoulfireMod;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.item.armortrim.TrimMaterial;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Dynamically merges the Soul Fire cyan-blue ({@code soulfire:crying_soul_crystal})
 * trim overlay quads onto 2D inventory/hand armor item models without modifying any vanilla item JSONs.
 */
@EventBusSubscriber(modid = SoulfireMod.MOD_ID, value = Dist.CLIENT)
public final class SoulTrimItemModelEvents {
    public static final ResourceKey<TrimMaterial> CRYING_SOUL_CRYSTAL_MATERIAL = ResourceKey.create(
            Registries.TRIM_MATERIAL,
            ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "crying_soul_crystal")
    );
    public static final ResourceKey<TrimMaterial> SOVEREIGN_EMBER_MATERIAL = ResourceKey.create(
            Registries.TRIM_MATERIAL,
            ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "sovereign_ember")
    );

    private static final Map<ArmorItem.Type, ModelResourceLocation> CRYSTAL_OVERLAYS = new EnumMap<>(ArmorItem.Type.class);
    private static final Map<ArmorItem.Type, ModelResourceLocation> SOVEREIGN_OVERLAYS = new EnumMap<>(ArmorItem.Type.class);

    static {
        CRYSTAL_OVERLAYS.put(ArmorItem.Type.HELMET, ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "item/trim_overlay_helmet_crying_soul_crystal")));
        CRYSTAL_OVERLAYS.put(ArmorItem.Type.CHESTPLATE, ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "item/trim_overlay_chestplate_crying_soul_crystal")));
        CRYSTAL_OVERLAYS.put(ArmorItem.Type.LEGGINGS, ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "item/trim_overlay_leggings_crying_soul_crystal")));
        CRYSTAL_OVERLAYS.put(ArmorItem.Type.BOOTS, ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "item/trim_overlay_boots_crying_soul_crystal")));

        SOVEREIGN_OVERLAYS.put(ArmorItem.Type.HELMET, ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "item/trim_overlay_helmet_sovereign_ember")));
        SOVEREIGN_OVERLAYS.put(ArmorItem.Type.CHESTPLATE, ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "item/trim_overlay_chestplate_sovereign_ember")));
        SOVEREIGN_OVERLAYS.put(ArmorItem.Type.LEGGINGS, ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "item/trim_overlay_leggings_sovereign_ember")));
        SOVEREIGN_OVERLAYS.put(ArmorItem.Type.BOOTS, ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "item/trim_overlay_boots_sovereign_ember")));
    }

    @SubscribeEvent
    public static void onRegisterAdditionalModels(ModelEvent.RegisterAdditional event) {
        for (ModelResourceLocation loc : CRYSTAL_OVERLAYS.values()) {
            event.register(loc);
        }
        for (ModelResourceLocation loc : SOVEREIGN_OVERLAYS.values()) {
            event.register(loc);
        }
    }

    @SubscribeEvent
    public static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        Map<ModelResourceLocation, BakedModel> models = event.getModels();
        Map<ArmorItem.Type, BakedModel> crystalOverlays = new EnumMap<>(ArmorItem.Type.class);
        Map<ArmorItem.Type, BakedModel> sovereignOverlays = new EnumMap<>(ArmorItem.Type.class);

        for (var entry : CRYSTAL_OVERLAYS.entrySet()) {
            BakedModel overlay = models.get(entry.getValue());
            if (overlay != null) {
                crystalOverlays.put(entry.getKey(), overlay);
            } else {
                SoulfireMod.LOGGER.warn("Missing baked trim overlay model: {}", entry.getValue());
            }
        }
        for (var entry : SOVEREIGN_OVERLAYS.entrySet()) {
            BakedModel overlay = models.get(entry.getValue());
            if (overlay != null) {
                sovereignOverlays.put(entry.getKey(), overlay);
            } else {
                SoulfireMod.LOGGER.warn("Missing baked trim overlay model: {}", entry.getValue());
            }
        }
        if (crystalOverlays.isEmpty() && sovereignOverlays.isEmpty()) return;

        for (Item item : BuiltInRegistries.ITEM) {
            if (!(item instanceof ArmorItem armor)) continue;
            BakedModel crystalOverlay = crystalOverlays.get(armor.getType());
            BakedModel sovereignOverlay = sovereignOverlays.get(armor.getType());
            if (crystalOverlay == null && sovereignOverlay == null) continue;

            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            ModelResourceLocation invLoc = ModelResourceLocation.inventory(id);
            BakedModel original = models.get(invLoc);
            if (original != null) {
                models.put(invLoc, new SoulTrimArmorModel(original, crystalOverlay, sovereignOverlay));
            }
        }
    }

    /**
     * Single-pass merged BakedModel combining base armor quads (preserving leather tintIndex=0)
     * followed by untinted (tintIndex=-1) Crying Soul Crystal trim overlay quads.
     * Critically overrides {@link #applyTransform} to return {@code this} so ItemRenderer preserves the merged model!
     */
    private static final class CombinedArmorTrimModel extends BakedModelWrapper<BakedModel> {
        private final List<BakedQuad> mergedNullQuads;
        private final Map<Direction, List<BakedQuad>> mergedSideQuads;

        CombinedArmorTrimModel(BakedModel base, BakedModel overlay) {
            super(base);
            this.mergedNullQuads = mergeQuads(base, overlay, null);
            this.mergedSideQuads = new EnumMap<>(Direction.class);
            for (Direction dir : Direction.values()) {
                this.mergedSideQuads.put(dir, mergeQuads(base, overlay, dir));
            }
        }

        private static List<BakedQuad> mergeQuads(BakedModel base, BakedModel overlay, @Nullable Direction side) {
            RandomSource randBase = RandomSource.create(42L);
            RandomSource randOverlay = RandomSource.create(42L);
            List<BakedQuad> baseList = base.getQuads(null, side, randBase, ModelData.EMPTY, null);
            List<BakedQuad> overlayList = overlay.getQuads(null, side, randOverlay, ModelData.EMPTY, null);
            List<BakedQuad> merged = new ArrayList<>(baseList.size() + overlayList.size());
            merged.addAll(baseList);
            for (BakedQuad q : overlayList) {
                // Force tintIndex = -1 so leather armor dye never tints the Soulfire trim overlay!
                merged.add(new BakedQuad(q.getVertices(), -1, q.getDirection(), q.getSprite(), q.isShade(), q.hasAmbientOcclusion()));
            }
            return List.copyOf(merged);
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand) {
            return side == null ? mergedNullQuads : mergedSideQuads.get(side);
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand,
                                        ModelData extraData, @Nullable RenderType renderType) {
            return side == null ? mergedNullQuads : mergedSideQuads.get(side);
        }

        @Override
        public List<BakedModel> getRenderPasses(ItemStack itemStack, boolean fabulous) {
            return List.of(this);
        }

        @Override
        public BakedModel applyTransform(ItemDisplayContext cameraTransformType, PoseStack poseStack, boolean applyLeftHandTransform) {
            originalModel.applyTransform(cameraTransformType, poseStack, applyLeftHandTransform);
            return this;
        }
    }

    private static final class SoulTrimArmorModel extends BakedModelWrapper<BakedModel> {
        private final ItemOverrides wrappedOverrides;

        SoulTrimArmorModel(BakedModel original, @Nullable BakedModel crystalOverlay, @Nullable BakedModel sovereignOverlay) {
            super(original);
            BakedModel combinedCrystal = crystalOverlay != null ? new CombinedArmorTrimModel(original, crystalOverlay) : null;
            BakedModel combinedSovereign = sovereignOverlay != null ? new CombinedArmorTrimModel(original, sovereignOverlay) : null;
            ItemOverrides delegate = original.getOverrides();
            this.wrappedOverrides = new ItemOverrides() {
                @Override
                public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level,
                                          @Nullable LivingEntity entity, int seed) {
                    ArmorTrim trim = stack.get(DataComponents.TRIM);
                    if (trim != null) {
                        if (combinedCrystal != null && trim.material().is(CRYING_SOUL_CRYSTAL_MATERIAL)) {
                            return combinedCrystal;
                        }
                        if (combinedSovereign != null && trim.material().is(SOVEREIGN_EMBER_MATERIAL)) {
                            return combinedSovereign;
                        }
                    }
                    return delegate.resolve(original, stack, level, entity, seed);
                }
            };
        }

        @Override
        public ItemOverrides getOverrides() {
            return wrappedOverrides;
        }
    }

    private SoulTrimItemModelEvents() {}
}
