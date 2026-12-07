package com.soulfire.registry;

import com.soulfire.SoulfireMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.alchemy.Potion;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

public final class ModPotions {
    public static final DeferredRegister<Potion> POTIONS =
            DeferredRegister.create(Registries.POTION, SoulfireMod.MOD_ID);

    // --- Soul Burn (燃魂药水): Awkward + Soul Blaze Powder ---
    public static final DeferredHolder<Potion, Potion> SOUL_BURN = POTIONS.register(
            "soul_burn",
            () -> new Potion("soul_burn",
                    new MobEffectInstance(ModMobEffects.SOUL_BURN, 900, 0))
    );

    public static final DeferredHolder<Potion, Potion> LONG_SOUL_BURN = POTIONS.register(
            "long_soul_burn",
            () -> new Potion("soul_burn",
                    new MobEffectInstance(ModMobEffects.SOUL_BURN, 1800, 0))
    );

    public static final DeferredHolder<Potion, Potion> STRONG_SOUL_BURN = POTIONS.register(
            "strong_soul_burn",
            () -> new Potion("soul_burn",
                    new MobEffectInstance(ModMobEffects.SOUL_BURN, 480, 1))
    );

    // --- Soul Sight (灵视药水): Awkward + Soul Ember Dust ---
    public static final DeferredHolder<Potion, Potion> SOUL_SIGHT = POTIONS.register(
            "soul_sight",
            () -> new Potion("soul_sight",
                    new MobEffectInstance(ModMobEffects.SOUL_SIGHT, 3600, 0))
    );

    public static final DeferredHolder<Potion, Potion> LONG_SOUL_SIGHT = POTIONS.register(
            "long_soul_sight",
            () -> new Potion("soul_sight",
                    new MobEffectInstance(ModMobEffects.SOUL_SIGHT, 9600, 0))
    );

    public static final DeferredHolder<Potion, Potion> STRONG_SOUL_SIGHT = POTIONS.register(
            "strong_soul_sight",
            () -> new Potion("soul_sight",
                    new MobEffectInstance(ModMobEffects.SOUL_SIGHT, 1800, 1))
    );

    // --- Soul Ward (镇魂药水): Awkward + Crying Soul Crystal ---
    public static final DeferredHolder<Potion, Potion> SOUL_WARD = POTIONS.register(
            "soul_ward",
            () -> new Potion("soul_ward",
                    new MobEffectInstance(ModMobEffects.SOUL_WARD, 3600, 0))
    );

    public static final DeferredHolder<Potion, Potion> LONG_SOUL_WARD = POTIONS.register(
            "long_soul_ward",
            () -> new Potion("soul_ward",
                    new MobEffectInstance(ModMobEffects.SOUL_WARD, 9600, 0))
    );

    public static final DeferredHolder<Potion, Potion> STRONG_SOUL_WARD = POTIONS.register(
            "strong_soul_ward",
            () -> new Potion("soul_ward",
                    new MobEffectInstance(ModMobEffects.SOUL_WARD, 1800, 1))
    );

    public static List<DeferredHolder<Potion, Potion>> allPotions() {
        return List.of(
                SOUL_BURN, LONG_SOUL_BURN, STRONG_SOUL_BURN,
                SOUL_SIGHT, LONG_SOUL_SIGHT, STRONG_SOUL_SIGHT,
                SOUL_WARD, LONG_SOUL_WARD, STRONG_SOUL_WARD
        );
    }

    private ModPotions() {}
}
