package com.soulfire.registry;

import com.soulfire.SoulfireMod;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;

import java.util.Optional;

public final class ModEnchantments {
    public static final ResourceKey<Enchantment> SOUL_ASPECT = ResourceKey.create(
            Registries.ENCHANTMENT,
            ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "soul_aspect")
    );

    public static final ResourceKey<Enchantment> SOUL_FLAME = ResourceKey.create(
            Registries.ENCHANTMENT,
            ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "soul_flame")
    );

    public static int getLevel(Level level, ItemStack stack, ResourceKey<Enchantment> key) {
        if (stack.isEmpty()) return 0;
        Optional<Holder.Reference<Enchantment>> holder = level.registryAccess()
                .lookup(Registries.ENCHANTMENT)
                .flatMap(lookup -> lookup.get(key));
        return holder.map(stack::getEnchantmentLevel).orElse(0);
    }

    public static Optional<Holder.Reference<Enchantment>> getHolder(HolderLookup.Provider provider, ResourceKey<Enchantment> key) {
        return provider.lookup(Registries.ENCHANTMENT).flatMap(lookup -> lookup.get(key));
    }

    private ModEnchantments() {}
}
