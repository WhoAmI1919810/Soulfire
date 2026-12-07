package com.soulfire.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Soul Sight (灵视): highlights nearby hostile mobs within {@code 12 + 8 * amplifier} blocks
 * (Lv I: 12m, Lv II: 20m), without granting Night Vision.
 */
public class SoulSightEffect extends MobEffect {
    public SoulSightEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x76FFE8);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration % 20 == 0;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.level().isClientSide) return true;
        double range = 12.0 + amplifier * 8.0;
        AABB box = entity.getBoundingBox().inflate(range);
        List<LivingEntity> nearby = entity.level().getEntitiesOfClass(LivingEntity.class, box,
                e -> e != entity && e.isAlive() && (e instanceof Enemy));
        for (LivingEntity target : nearby) {
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, true, false, false));
        }
        return true;
    }
}
