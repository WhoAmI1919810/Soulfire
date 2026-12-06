package com.soulfire.registry;

import com.soulfire.SoulfireMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.alchemy.Potion;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModPotions {
    public static final DeferredRegister<Potion> POTIONS =
            DeferredRegister.create(Registries.POTION, SoulfireMod.MOD_ID);

    public static final DeferredHolder<Potion, Potion> SOUL_SIGHT = POTIONS.register(
            "soul_sight",
            () -> new Potion("soul_sight",
                    new MobEffectInstance(ModMobEffects.SOUL_SIGHT, 3600, 0),
                    new MobEffectInstance(MobEffects.NIGHT_VISION, 3600, 0))
    );

    public static final DeferredHolder<Potion, Potion> LONG_SOUL_SIGHT = POTIONS.register(
            "long_soul_sight",
            () -> new Potion("soul_sight",
                    new MobEffectInstance(ModMobEffects.SOUL_SIGHT, 9600, 0),
                    new MobEffectInstance(MobEffects.NIGHT_VISION, 9600, 0))
    );

    public static final DeferredHolder<Potion, Potion> SOUL_WARD = POTIONS.register(
            "soul_ward",
            () -> new Potion("soul_ward",
                    new MobEffectInstance(ModMobEffects.SOUL_WARD, 3600, 0),
                    new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 3600, 0))
    );

    public static final DeferredHolder<Potion, Potion> LONG_SOUL_WARD = POTIONS.register(
            "long_soul_ward",
            () -> new Potion("soul_ward",
                    new MobEffectInstance(ModMobEffects.SOUL_WARD, 9600, 0),
                    new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 9600, 0))
    );

    private ModPotions() {}
}
