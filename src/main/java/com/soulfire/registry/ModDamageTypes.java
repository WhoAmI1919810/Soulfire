package com.soulfire.registry;

import com.soulfire.SoulfireMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public final class ModDamageTypes {
    public static final ResourceKey<DamageType> SOUL_BURN = ResourceKey.create(
            Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "soul_burn")
    );

    public static final ResourceKey<DamageType> SOUL_BURST = ResourceKey.create(
            Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "soul_burst")
    );

    public static DamageSource soulBurn(Level level) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(SOUL_BURN));
    }

    public static DamageSource soulBurn(Level level, @Nullable Entity direct, @Nullable Entity cause) {
        return new DamageSource(
                level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(SOUL_BURN),
                direct,
                cause
        );
    }

    public static DamageSource soulBurst(Level level) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(SOUL_BURST));
    }

    public static DamageSource soulBurst(Level level, @Nullable Entity direct, @Nullable Entity cause) {
        return new DamageSource(
                level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(SOUL_BURST),
                direct,
                cause
        );
    }

    public static boolean isSoulDamage(@Nullable DamageSource source) {
        return source != null && (source.is(SOUL_BURN) || source.is(SOUL_BURST));
    }

    private ModDamageTypes() {}
}
