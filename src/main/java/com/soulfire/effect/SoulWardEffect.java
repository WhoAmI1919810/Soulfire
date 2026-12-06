package com.soulfire.effect;

import com.soulfire.soul.SoulBurnHelper;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/**
 * Soul Ward (镇魂): grants full immunity to Soul Burn, immediately extinguishes active Soul Burn,
 * and dampens Wither / fire hazards.
 */
public class SoulWardEffect extends MobEffect {
    public SoulWardEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x9B42E8);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration % 10 == 0;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (!entity.level().isClientSide && SoulBurnHelper.isSoulBurning(entity)) {
            SoulBurnHelper.clearSoulBurn(entity);
        }
        return true;
    }
}
