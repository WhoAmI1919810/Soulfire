package com.soulfire.registry;

import com.soulfire.SoulfireMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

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

                        output.accept(ModItems.SOUL_BLAZE_ROD.get());
                        output.accept(ModItems.SOUL_BLAZE_POWDER.get());
                        output.accept(ModItems.CRYING_SOUL_CRYSTAL.get());
                        output.accept(ModItems.SOUL_EMBER_DUST.get());

                        output.accept(ModItems.SOUL_STAFF.get());
                        output.accept(ModItems.SOUL_LANTERN_ITEM.get());
                        output.accept(ModItems.SOUL_FLINT_AND_STEEL.get());
                        output.accept(ModItems.SOUL_FIRE_CHARGE.get());
                        output.accept(ModItems.SOUL_FLARE_ROCKET.get());
                        output.accept(ModItems.EYE_OF_SOUL.get());
                        output.accept(ModItems.SOUL_SEARED_MEAT.get());

                        output.accept(PotionContents.createItemStack(net.minecraft.world.item.Items.POTION, ModPotions.SOUL_SIGHT));
                        output.accept(PotionContents.createItemStack(net.minecraft.world.item.Items.POTION, ModPotions.SOUL_WARD));

                        output.accept(ModItems.SOUL_BLAZE_SPAWN_EGG.get());
                        output.accept(ModItems.CINDERED_SKELETON_SPAWN_EGG.get());
                    })
                    .build()
    );

    private ModCreativeTabs() {}
}
