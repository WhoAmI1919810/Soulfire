package com.soulfire.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * Soul Burn (魂燃) status effect:
 * - Breaks fire immunity specifically against Soul Fire so fire-immune Nether mobs take Soul Fire DoT.
 * - Primes the afflicted entity for Soul Burst (魂爆) detonation (which removes this effect).
 * - Triggers Soul Sand / Soul Soil terrain synergies and Soul Ember death harvest.
 * - Visualized by clean, non-obstructive orbiting blue particles (distinct from Soul Fire flames!).
 */
public class SoulBurnEffect extends MobEffect {
    public SoulBurnEffect() {
        super(MobEffectCategory.HARMFUL, 0x12C9EE);
    }
}
