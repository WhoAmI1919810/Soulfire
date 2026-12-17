package com.soulfire.registry;

import com.soulfire.SoulfireMod;
import com.soulfire.item.EyeOfSoulItem;
import com.soulfire.item.SanctumMapItem;
import com.soulfire.item.SoulFireChargeItem;
import com.soulfire.item.SoulFlareRocketItem;
import com.soulfire.item.SoulFlintAndSteelItem;
import com.soulfire.item.SoulLanternItem;
import com.soulfire.item.SoulStaffItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SmithingTemplateItem;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(SoulfireMod.MOD_ID);

    // Block items
    public static final DeferredItem<BlockItem> SOUL_ANCHOR = ITEMS.registerSimpleBlockItem(
            "soul_anchor", ModBlocks.SOUL_ANCHOR, new Item.Properties().rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<BlockItem> SOUL_BRAZIER = ITEMS.registerSimpleBlockItem(
            "soul_brazier", ModBlocks.SOUL_BRAZIER, new Item.Properties().rarity(Rarity.UNCOMMON).fireResistant());
    public static final DeferredItem<BlockItem> SOUL_FLAME_VENT = ITEMS.registerSimpleBlockItem(
            "soul_flame_vent", ModBlocks.SOUL_FLAME_VENT, new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> SOUL_SENSOR_LANTERN = ITEMS.registerSimpleBlockItem(
            "soul_sensor_lantern", ModBlocks.SOUL_SENSOR_LANTERN, new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> SOUL_ROD = ITEMS.registerSimpleBlockItem(
            "soul_rod", ModBlocks.SOUL_ROD, new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> SOUL_RUNED_OBSIDIAN = ITEMS.registerSimpleBlockItem(
            "soul_runed_obsidian", ModBlocks.SOUL_RUNED_OBSIDIAN, new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> CINDERED_SKULL = ITEMS.registerSimpleBlockItem(
            "cindered_skull", ModBlocks.CINDERED_SKULL, new Item.Properties().rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<BlockItem> CRYING_SOUL_ALTAR = ITEMS.registerSimpleBlockItem(
            "crying_soul_altar", ModBlocks.CRYING_SOUL_ALTAR, new Item.Properties().rarity(Rarity.EPIC).fireResistant());

    // Soul Sand Valley & Cold-Flame building block items
    public static final DeferredItem<BlockItem> SOUL_BRICKS = ITEMS.registerSimpleBlockItem(
            "soul_bricks", ModBlocks.SOUL_BRICKS, new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> SOUL_BRICK_STAIRS = ITEMS.registerSimpleBlockItem(
            "soul_brick_stairs", ModBlocks.SOUL_BRICK_STAIRS, new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> SOUL_BRICK_SLAB = ITEMS.registerSimpleBlockItem(
            "soul_brick_slab", ModBlocks.SOUL_BRICK_SLAB, new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> SOUL_BRICK_WALL = ITEMS.registerSimpleBlockItem(
            "soul_brick_wall", ModBlocks.SOUL_BRICK_WALL, new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> CHISELED_SOUL_BRICKS = ITEMS.registerSimpleBlockItem(
            "chiseled_soul_bricks", ModBlocks.CHISELED_SOUL_BRICKS, new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> SOUL_GLASS = ITEMS.registerSimpleBlockItem(
            "soul_glass", ModBlocks.SOUL_GLASS, new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> SOUL_GLASS_PANE = ITEMS.registerSimpleBlockItem(
            "soul_glass_pane", ModBlocks.SOUL_GLASS_PANE, new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> SOULFIRE_LAMP = ITEMS.registerSimpleBlockItem(
            "soulfire_lamp", ModBlocks.SOULFIRE_LAMP, new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> SOUL_GRATE = ITEMS.registerSimpleBlockItem(
            "soul_grate", ModBlocks.SOUL_GRATE, new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> SOUL_VEINED_BASALT = ITEMS.registerSimpleBlockItem(
            "soul_veined_basalt", ModBlocks.SOUL_VEINED_BASALT, new Item.Properties().fireResistant());

    // Core materials
    public static final DeferredItem<Item> SOUL_BLAZE_ROD = ITEMS.register(
            "soul_blaze_rod", () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON).fireResistant()));
    public static final DeferredItem<Item> SOUL_BLAZE_POWDER = ITEMS.register(
            "soul_blaze_powder", () -> new Item(new Item.Properties().fireResistant()));
    public static final DeferredItem<Item> CRYING_SOUL_CRYSTAL = ITEMS.register(
            "crying_soul_crystal", () -> new Item(new Item.Properties().rarity(Rarity.RARE).fireResistant()));
    public static final DeferredItem<Item> SOUL_EMBER_DUST = ITEMS.register(
            "soul_ember_dust", () -> new Item(new Item.Properties().fireResistant()));
    public static final DeferredItem<Item> SOVEREIGN_EMBER = ITEMS.register(
            "sovereign_ember", () -> new Item(new Item.Properties().rarity(Rarity.EPIC).fireResistant()));
    public static final DeferredItem<SmithingTemplateItem> SOULFIRE_ARMOR_TRIM_SMITHING_TEMPLATE = ITEMS.register(
            "soulfire_armor_trim_smithing_template",
            () -> SmithingTemplateItem.createArmorTrimTemplate(
                    ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "soulfire")
            ));
    public static final DeferredItem<SmithingTemplateItem> SOVEREIGN_ARMOR_TRIM_SMITHING_TEMPLATE = ITEMS.register(
            "sovereign_armor_trim_smithing_template",
            () -> SmithingTemplateItem.createArmorTrimTemplate(
                    ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "sovereign")
            ));

    // Consumables & tools
    public static final DeferredItem<SoulFireChargeItem> SOUL_FIRE_CHARGE = ITEMS.register(
            "soul_fire_charge", () -> new SoulFireChargeItem(new Item.Properties().fireResistant()));
    public static final DeferredItem<SoulFlareRocketItem> SOUL_FLARE_ROCKET = ITEMS.register(
            "soul_flare_rocket", () -> new SoulFlareRocketItem(new Item.Properties().fireResistant()));
    public static final DeferredItem<EyeOfSoulItem> EYE_OF_SOUL = ITEMS.register(
            "eye_of_soul", () -> new EyeOfSoulItem(new Item.Properties().rarity(Rarity.UNCOMMON).fireResistant()));
    public static final DeferredItem<SanctumMapItem> SANCTUM_CHART = ITEMS.register(
            "sanctum_chart", () -> new SanctumMapItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant()));
    public static final DeferredItem<SoulStaffItem> SOUL_STAFF = ITEMS.register(
            "soul_staff", () -> new SoulStaffItem(new Item.Properties().stacksTo(1).durability(384).rarity(Rarity.RARE).fireResistant()));
    public static final DeferredItem<SoulFlintAndSteelItem> SOUL_FLINT_AND_STEEL = ITEMS.register(
            "soul_flint_and_steel", () -> new SoulFlintAndSteelItem(new Item.Properties().stacksTo(1).durability(128).fireResistant()));
    public static final DeferredItem<SoulLanternItem> SOUL_LANTERN_ITEM = ITEMS.register(
            "soul_lantern_item", () -> new SoulLanternItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON).fireResistant()));
    public static final DeferredItem<SoulLanternItem> CREATIVE_SOUL_LANTERN = ITEMS.register(
            "creative_soul_lantern", () -> new SoulLanternItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant(), true));

    // Spawn eggs
    public static final DeferredItem<DeferredSpawnEggItem> SOUL_BLAZE_SPAWN_EGG = ITEMS.register(
            "soul_blaze_spawn_egg", () -> new DeferredSpawnEggItem(ModEntities.SOUL_BLAZE, 0x161224, 0x49F0FF, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> CINDERED_SKELETON_SPAWN_EGG = ITEMS.register(
            "cindered_skeleton_spawn_egg", () -> new DeferredSpawnEggItem(ModEntities.CINDERED_SKELETON, 0x524E4C, 0x38D6F0, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> SOUL_SOVEREIGN_SPAWN_EGG = ITEMS.register(
            "soul_sovereign_spawn_egg", () -> new DeferredSpawnEggItem(ModEntities.SOUL_SOVEREIGN, 0x27213B, 0x49F0FF, new Item.Properties().rarity(Rarity.EPIC)));

    private ModItems() {}
}
