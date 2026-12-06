package com.soulfire.soul;

import com.soulfire.registry.ModItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Registry of Zero-GUI Throw-Into-Soul-Fire Infusion (丢物淬魂) recipes.
 */
public final class SoulInfusionRecipes {
    private static final Map<Item, Supplier<? extends Item>> RECIPES = new HashMap<>();

    static {
        RECIPES.put(Items.FIRE_CHARGE, ModItems.SOUL_FIRE_CHARGE);
        RECIPES.put(Items.TORCH, () -> Items.SOUL_TORCH);
        RECIPES.put(Items.LANTERN, () -> Items.SOUL_LANTERN);
        RECIPES.put(Items.SAND, () -> Items.SOUL_SAND);
        RECIPES.put(Items.RED_SAND, () -> Items.SOUL_SAND);
        RECIPES.put(Items.BLAZE_POWDER, ModItems.SOUL_BLAZE_POWDER);
        RECIPES.put(Items.AMETHYST_SHARD, ModItems.SOUL_EMBER_DUST);

        // Soul-Seared Meat (魂炙肉)
        RECIPES.put(Items.BEEF, ModItems.SOUL_SEARED_MEAT);
        RECIPES.put(Items.PORKCHOP, ModItems.SOUL_SEARED_MEAT);
        RECIPES.put(Items.MUTTON, ModItems.SOUL_SEARED_MEAT);
        RECIPES.put(Items.CHICKEN, ModItems.SOUL_SEARED_MEAT);
        RECIPES.put(Items.RABBIT, ModItems.SOUL_SEARED_MEAT);
        RECIPES.put(Items.COD, ModItems.SOUL_SEARED_MEAT);
        RECIPES.put(Items.SALMON, ModItems.SOUL_SEARED_MEAT);
    }

    public static Optional<ItemStack> findResult(ItemStack input) {
        if (input.isEmpty()) return Optional.empty();
        Supplier<? extends Item> out = RECIPES.get(input.getItem());
        if (out == null) return Optional.empty();
        return Optional.of(new ItemStack(out.get(), input.getCount()));
    }

    private SoulInfusionRecipes() {}
}
