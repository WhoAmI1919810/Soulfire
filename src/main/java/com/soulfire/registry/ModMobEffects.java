package com.soulfire.registry;

import com.soulfire.SoulfireMod;
import com.soulfire.effect.SoulBurnEffect;
import com.soulfire.effect.SoulSightEffect;
import com.soulfire.effect.SoulWardEffect;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMobEffects {
    public static final DeferredRegister<MobEffect> MOB_EFFECTS =
            DeferredRegister.create(Registries.MOB_EFFECT, SoulfireMod.MOD_ID);

    public static final DeferredHolder<MobEffect, MobEffect> SOUL_BURN =
            MOB_EFFECTS.register("soul_burn", SoulBurnEffect::new);

    public static final DeferredHolder<MobEffect, MobEffect> SOUL_SIGHT =
            MOB_EFFECTS.register("soul_sight", SoulSightEffect::new);

    public static final DeferredHolder<MobEffect, MobEffect> SOUL_WARD =
            MOB_EFFECTS.register("soul_ward", SoulWardEffect::new);

    private ModMobEffects() {}
}
