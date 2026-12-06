package com.soulfire.soul;

import com.soulfire.SoulfireMod;
import com.soulfire.entity.SoulEmberEntity;
import com.soulfire.registry.ModAttachments;
import com.soulfire.registry.ModDamageTypes;
import com.soulfire.registry.ModEnchantments;
import com.soulfire.registry.ModMobEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Runtime event driver for SM-1 (Soul Burn ticking, terrain synergy, enchantments, death harvest).
 */
@EventBusSubscriber(modid = SoulfireMod.MOD_ID)
public final class SoulBurnEvents {

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        Entity entity = event.getEntity();
        if (entity.level().isClientSide) return;

        // Tick arrows flying through soul fire -> handled in SoulWorldInfusionHandler; here tick LivingEntity SoulBurn.
        if (!(entity instanceof LivingEntity living)) return;

        // Standing directly inside vanilla minecraft:soul_fire applies Soul Burn cleanly!
        if (living.tickCount % 5 == 0 && living.level().getBlockState(living.blockPosition()).is(Blocks.SOUL_FIRE)) {
            SoulBurnHelper.applySoulBurn(living, 80, false);
        }

        if (!living.hasData(ModAttachments.SOUL_BURN.get())) return;
        SoulBurnData data = living.getData(ModAttachments.SOUL_BURN.get());

        if (data.getBurstCooldown() > 0) {
            data.setBurstCooldown(data.getBurstCooldown() - 1);
        }

        int ticks = data.getTicksRemaining();
        if (ticks <= 0) return;

        // Soul Ward clears immediately
        if (living.hasEffect(ModMobEffects.SOUL_WARD)) {
            SoulBurnHelper.clearSoulBurn(living);
            return;
        }

        // Cold flame decay: rain does NOT extinguish; deep water decays slightly faster
        int decay = living.isInWater() ? 3 : 1;
        int remaining = Math.max(0, ticks - decay);
        data.setTicksRemaining(remaining);

        // Damage cadence every 20 ticks
        if (remaining > 0 && remaining % 20 == 0 && living.level() instanceof ServerLevel serverLevel) {
            boolean fireImmune = living.fireImmune();
            float dmg = fireImmune
                    ? (data.isReinforced() ? 3.0F : 2.5F)
                    : (data.isReinforced() ? 2.0F : 1.5F);
            living.hurt(ModDamageTypes.soulBurn(serverLevel), dmg);

            // Cyan ember wisps
            serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    living.getX(), living.getY() + living.getBbHeight() * 0.55, living.getZ(),
                    4, living.getBbWidth() * 0.35, living.getBbHeight() * 0.25, living.getBbWidth() * 0.35, 0.02);
        }

        // Terrain synergies every 10 ticks
        if (remaining > 0 && living.tickCount % 10 == 0) {
            if (SoulBurnHelper.isStandingOnSoulSand(living)) {
                living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 35, 1, true, false, true));
            } else if (SoulBurnHelper.isStandingOnSoulSoil(living) && living.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.SOUL, living.getX(), living.getY() + 0.15, living.getZ(),
                        1, 0.25, 0.05, 0.25, 0.01);
            }
        }

        if (remaining == 0) {
            data.setReinforced(false);
            SoulBurnHelper.syncToTracking(living, data, true);
        } else {
            SoulBurnHelper.syncToTracking(living, data, false);
        }
    }

    @SubscribeEvent
    public static void onEnderTeleport(EntityTeleportEvent.EnderEntity event) {
        Entity entity = event.getEntity();
        if (SoulBurnHelper.isSoulBurning(entity) && SoulBurnHelper.isStandingOnSoulSand(entity)) {
            event.setCanceled(true);
            if (entity.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                        entity.getX(), entity.getY() + 1.0, entity.getZ(),
                        10, 0.35, 0.6, 0.35, 0.03);
            }
        }
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide) return;
        // Mark arrows fired from a bow enchanted with soulfire:soul_flame!
        if (event.getEntity() instanceof AbstractArrow arrow && arrow.getOwner() instanceof LivingEntity shooter) {
            ItemStack weapon = shooter.getUseItem().isEmpty() ? shooter.getMainHandItem() : shooter.getUseItem();
            if (ModEnchantments.getLevel(event.getLevel(), weapon, ModEnchantments.SOUL_FLAME) > 0) {
                SoulBurnHelper.markSoulArrow(arrow);
            }
        }
    }

    @SubscribeEvent
    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide) return;

        Entity direct = event.getSource().getDirectEntity();
        Entity attacker = event.getSource().getEntity();

        // 1. Soul Arrow hit -> apply Soul Burn!
        if (direct instanceof AbstractArrow arrow && SoulBurnHelper.isSoulArrow(arrow)) {
            SoulBurnHelper.applySoulBurn(target, 120, false);
        }

        // 2. Melee Soul Aspect enchantment -> apply Soul Burn!
        if (direct instanceof LivingEntity melee && direct == attacker) {
            ItemStack mainHand = melee.getMainHandItem();
            int level = ModEnchantments.getLevel(target.level(), mainHand, ModEnchantments.SOUL_ASPECT);
            if (level > 0) {
                SoulBurnHelper.applySoulBurn(target, 80 + level * 40, level >= 2);
            }
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity dying = event.getEntity();
        if (!(dying.level() instanceof ServerLevel level)) return;
        if (!(dying instanceof Mob)) return;
        if (!SoulBurnHelper.isSoulBurning(dying)) return;

        // Harvest 1..3 floating Soul Embers (余魂微粒)
        int count = dying.getMaxHealth() >= 30.0F ? 3 : (dying.getMaxHealth() >= 18.0F ? 2 : 1);
        for (int i = 0; i < count; i++) {
            SoulEmberEntity ember = new SoulEmberEntity(level,
                    dying.getX() + (level.random.nextDouble() - 0.5) * 0.6,
                    dying.getY() + dying.getBbHeight() * 0.5,
                    dying.getZ() + (level.random.nextDouble() - 0.5) * 0.6);
            ember.setDeltaMovement(
                    (level.random.nextDouble() - 0.5) * 0.14,
                    0.12 + level.random.nextDouble() * 0.08,
                    (level.random.nextDouble() - 0.5) * 0.14
            );
            level.addFreshEntity(ember);
        }
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SoulBurnHelper.syncToPlayer(player, event.getTarget());
        }
    }

    private SoulBurnEvents() {}
}
