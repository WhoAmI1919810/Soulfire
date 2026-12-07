package com.soulfire.soul;

import com.soulfire.SoulfireMod;
import com.soulfire.registry.ModEnchantments;
import com.soulfire.registry.ModItems;
import com.soulfire.registry.ModPotions;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;

import java.util.Optional;

/**
 * Handles Anvil enchantment upgrades (Fire Aspect -> Soul Aspect, Flame -> Soul Flame)
 * and Brewing Stand recipes (Soul Burn, Soul Sight, and Soul Ward potions with extended & strong variants;
 * vanilla container mixes automatically enable Splash, Lingering, and Tipped Arrow forms for all 9 entries).
 */
@EventBusSubscriber(modid = SoulfireMod.MOD_ID)
public final class SoulUpgradeEvents {

    @SubscribeEvent
    public static void onRegisterBrewingRecipes(RegisterBrewingRecipesEvent event) {
        var builder = event.getBuilder();

        // Soul Burn (燃魂药水): Awkward + Soul Blaze Powder
        builder.addMix(Potions.AWKWARD, ModItems.SOUL_BLAZE_POWDER.get(), ModPotions.SOUL_BURN);
        builder.addMix(ModPotions.SOUL_BURN, Items.REDSTONE, ModPotions.LONG_SOUL_BURN);
        builder.addMix(ModPotions.SOUL_BURN, Items.GLOWSTONE_DUST, ModPotions.STRONG_SOUL_BURN);

        // Soul Sight (灵视药水): Awkward + Soul Ember Dust
        builder.addMix(Potions.AWKWARD, ModItems.SOUL_EMBER_DUST.get(), ModPotions.SOUL_SIGHT);
        builder.addMix(ModPotions.SOUL_SIGHT, Items.REDSTONE, ModPotions.LONG_SOUL_SIGHT);
        builder.addMix(ModPotions.SOUL_SIGHT, Items.GLOWSTONE_DUST, ModPotions.STRONG_SOUL_SIGHT);

        // Soul Ward (镇魂药水): Awkward + Crying Soul Crystal
        builder.addMix(Potions.AWKWARD, ModItems.CRYING_SOUL_CRYSTAL.get(), ModPotions.SOUL_WARD);
        builder.addMix(ModPotions.SOUL_WARD, Items.REDSTONE, ModPotions.LONG_SOUL_WARD);
        builder.addMix(ModPotions.SOUL_WARD, Items.GLOWSTONE_DUST, ModPotions.STRONG_SOUL_WARD);
    }

    @SubscribeEvent
    public static void onAnvilUpdate(AnvilUpdateEvent event) {
        ItemStack left = event.getLeft();
        ItemStack right = event.getRight();
        if (left.isEmpty() || right.isEmpty()) return;

        // Soul Enchanted Books are exclusive to mod structure loot (Crying Soul Tower) and cannot be crafted on an Anvil!
        if (left.is(Items.ENCHANTED_BOOK)) return;

        // Upgrading vanilla Fire Aspect / Flame on weapons strictly requires a Soul Blaze Rod catalyst!
        if (!right.is(ModItems.SOUL_BLAZE_ROD.get())) return;

        HolderLookup.Provider registries = event.getPlayer().level().registryAccess();
        Optional<Holder.Reference<Enchantment>> fireAspectOpt = registries.lookup(Registries.ENCHANTMENT)
                .flatMap(l -> l.get(Enchantments.FIRE_ASPECT));
        Optional<Holder.Reference<Enchantment>> flameOpt = registries.lookup(Registries.ENCHANTMENT)
                .flatMap(l -> l.get(Enchantments.FLAME));
        Optional<Holder.Reference<Enchantment>> soulAspectOpt = ModEnchantments.getHolder(registries, ModEnchantments.SOUL_ASPECT);
        Optional<Holder.Reference<Enchantment>> soulFlameOpt = ModEnchantments.getHolder(registries, ModEnchantments.SOUL_FLAME);

        if (fireAspectOpt.isEmpty() || flameOpt.isEmpty() || soulAspectOpt.isEmpty() || soulFlameOpt.isEmpty()) {
            return;
        }

        ItemEnchantments current = EnchantmentHelper.getEnchantmentsForCrafting(left);
        int fireAspectLvl = current.getLevel(fireAspectOpt.get());
        int flameLvl = current.getLevel(flameOpt.get());

        if (fireAspectLvl <= 0 && flameLvl <= 0) return;

        ItemStack out = left.copy();
        ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(current);
        int cost = 0;

        if (fireAspectLvl > 0) {
            mutable.set(fireAspectOpt.get(), 0);
            mutable.set(soulAspectOpt.get(), Math.max(fireAspectLvl, current.getLevel(soulAspectOpt.get())));
            cost += 5 * fireAspectLvl;
        }
        if (flameLvl > 0) {
            mutable.set(flameOpt.get(), 0);
            mutable.set(soulFlameOpt.get(), 1);
            cost += 6;
        }

        EnchantmentHelper.setEnchantments(out, mutable.toImmutable());
        event.setOutput(out);
        event.setCost(cost);
        event.setMaterialCost(1);
    }

    private SoulUpgradeEvents() {}
}
