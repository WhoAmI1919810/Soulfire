package com.soulfire.registry;

import com.soulfire.SoulfireMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, SoulfireMod.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> SOULFIRE_TAB = CREATIVE_TABS.register(
            "soulfire",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.soulfire"))
                    .icon(() -> new ItemStack(ModItems.CRYING_SOUL_CRYSTAL.get()))
                    .displayItems((params, output) -> {
                        output.accept(ModItems.SOUL_ANCHOR.get());
                        output.accept(ModItems.SOUL_BRAZIER.get());
                        output.accept(ModItems.SOUL_FLAME_VENT.get());
                        output.accept(ModItems.SOUL_SENSOR_LANTERN.get());
                        output.accept(ModItems.SOUL_ROD.get());
                        output.accept(ModItems.SOUL_RUNED_OBSIDIAN.get());
                        output.accept(ModItems.SOUL_BRICKS.get());
                        output.accept(ModItems.SOUL_BRICK_STAIRS.get());
                        output.accept(ModItems.SOUL_BRICK_SLAB.get());
                        output.accept(ModItems.SOUL_BRICK_WALL.get());
                        output.accept(ModItems.CHISELED_SOUL_BRICKS.get());
                        output.accept(ModItems.SOUL_GLASS.get());
                        output.accept(ModItems.SOUL_GLASS_PANE.get());
                        output.accept(ModItems.SOULFIRE_LAMP.get());
                        output.accept(ModItems.SOUL_GRATE.get());
                        output.accept(ModItems.SOUL_VEINED_BASALT.get());
                        output.accept(ModItems.CINDERED_SKULL.get());
                        output.accept(ModItems.CRYING_SOUL_ALTAR.get());

                        output.accept(ModItems.SOUL_BLAZE_ROD.get());
                        output.accept(ModItems.SOUL_BLAZE_POWDER.get());
                        output.accept(ModItems.CRYING_SOUL_CRYSTAL.get());
                        output.accept(ModItems.SOUL_EMBER_DUST.get());
                        output.accept(ModItems.SOVEREIGN_EMBER.get());
                        output.accept(ModItems.SOULFIRE_ARMOR_TRIM_SMITHING_TEMPLATE.get());
                        output.accept(ModItems.SOVEREIGN_ARMOR_TRIM_SMITHING_TEMPLATE.get());

                        output.accept(ModItems.SOUL_STAFF.get());
                        output.accept(ModItems.SOUL_LANTERN_ITEM.get());
                        output.accept(ModItems.CREATIVE_SOUL_LANTERN.get());
                        output.accept(ModItems.SOUL_FLINT_AND_STEEL.get());
                        output.accept(ModItems.SOUL_FIRE_CHARGE.get());
                        output.accept(ModItems.SOUL_FLARE_ROCKET.get());
                        output.accept(ModItems.EYE_OF_SOUL.get());
                        output.accept(ModItems.SANCTUM_CHART.get());

                        output.accept(ModItems.SOUL_BLAZE_SPAWN_EGG.get());
                        output.accept(ModItems.CINDERED_SKELETON_SPAWN_EGG.get());
                        output.accept(ModItems.SOUL_SOVEREIGN_SPAWN_EGG.get());

                        // All 3 mod potions (Soul Burn, Soul Sight, Soul Ward) x 3 tiers (Base, Extended, Strong)
                        // x 4 forms (Drinkable, Splash, Lingering, Tipped Arrow) = 36 stacks
                        List<DeferredHolder<Potion, Potion>> allPotions = ModPotions.allPotions();
                        for (Item container : List.of(Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION, Items.TIPPED_ARROW)) {
                            for (DeferredHolder<Potion, Potion> potion : allPotions) {
                                output.accept(PotionContents.createItemStack(container, potion));
                            }
                        }
                    })
                    .build()
    );

    private ModCreativeTabs() {}
}
