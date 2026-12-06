package com.soulfire.soul;

import com.soulfire.entity.CinderedSkeletonEntity;
import com.soulfire.entity.SoulBlazeEntity;
import com.soulfire.network.SyncSoulBurnPayload;
import com.soulfire.registry.ModAttachments;
import com.soulfire.registry.ModDamageTypes;
import com.soulfire.registry.ModMobEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Authoritative helper for SM-1 (Soul Burn & Soul Burst).
 */
public final class SoulBurnHelper {
    public static final int BURST_COOLDOWN_TICKS = 30;
    public static final double BASE_BURST_RADIUS = 3.5;
    public static final double SOUL_SOIL_BURST_RADIUS = 5.0;

    public static boolean isSoulBurning(Entity entity) {
        if (!entity.hasData(ModAttachments.SOUL_BURN.get())) return false;
        return entity.getData(ModAttachments.SOUL_BURN.get()).getTicksRemaining() > 0;
    }

    public static int getSoulBurnTicks(Entity entity) {
        if (!entity.hasData(ModAttachments.SOUL_BURN.get())) return 0;
        return entity.getData(ModAttachments.SOUL_BURN.get()).getTicksRemaining();
    }

    public static boolean isSoulArrow(AbstractArrow arrow) {
        if (!arrow.hasData(ModAttachments.SOUL_BURN.get())) return false;
        return arrow.getData(ModAttachments.SOUL_BURN.get()).isSoulArrow();
    }

    public static void markSoulArrow(AbstractArrow arrow) {
        SoulBurnData data = arrow.getData(ModAttachments.SOUL_BURN.get());
        if (!data.isSoulArrow()) {
            data.setSoulArrow(true);
            arrow.clearFire();
            syncToTracking(arrow, data, true);
        }
    }

    public static void applySoulBurn(LivingEntity target, int durationTicks, boolean reinforced) {
        if (target.level().isClientSide || durationTicks <= 0) return;
        if (target.hasEffect(ModMobEffects.SOUL_WARD)) return;

        // Notify Soul Blaze & Cindered Skeleton special FSM transitions!
        if (target instanceof SoulBlazeEntity blaze) {
            blaze.onSoulIgnited();
        }
        if (target instanceof CinderedSkeletonEntity cindered && cindered.isAshPile()) {
            cindered.purifyFromAsh(null);
            return;
        }

        SoulBurnData data = target.getData(ModAttachments.SOUL_BURN.get());
        int nextTicks = Math.max(data.getTicksRemaining(), durationTicks);
        data.setTicksRemaining(nextTicks);
        if (reinforced) {
            data.setReinforced(true);
        }
        syncToTracking(target, data, false);
    }

    public static void clearSoulBurn(Entity entity) {
        if (entity.level().isClientSide || !entity.hasData(ModAttachments.SOUL_BURN.get())) return;
        SoulBurnData data = entity.getData(ModAttachments.SOUL_BURN.get());
        if (data.getTicksRemaining() > 0) {
            data.setTicksRemaining(0);
            data.setReinforced(false);
            syncToTracking(entity, data, true);
        }
    }

    public static boolean isStandingOn(Entity entity, net.minecraft.world.level.block.Block block) {
        Level level = entity.level();
        BlockPos below = entity.getBlockPosBelowThatAffectsMyMovement();
        BlockState s1 = level.getBlockState(below);
        if (s1.is(block)) return true;
        BlockState s2 = level.getBlockState(entity.blockPosition().below());
        return s2.is(block);
    }

    public static boolean isStandingOnSoulSand(Entity entity) {
        return isStandingOn(entity, Blocks.SOUL_SAND);
    }

    public static boolean isStandingOnSoulSoil(Entity entity) {
        return isStandingOn(entity, Blocks.SOUL_SOIL);
    }

    /**
     * Triggers Soul Burst (魂焰迸裂) on a Soul Burning target.
     * Enforces hard anti-recursion guard: burstCooldown MUST be 0, and is set BEFORE AoE damage!
     */
    public static boolean triggerSoulBurst(LivingEntity target, @Nullable Entity direct, @Nullable Entity attacker) {
        if (!(target.level() instanceof ServerLevel level)) return false;
        if (!target.hasData(ModAttachments.SOUL_BURN.get())) return false;

        SoulBurnData data = target.getData(ModAttachments.SOUL_BURN.get());
        if (data.getTicksRemaining() <= 0 || data.getBurstCooldown() > 0) {
            return false;
        }

        // Compute cash-out burst damage
        float bonusDamage = Mth.clamp((data.getTicksRemaining() / 20.0F) * 1.25F, 2.5F, 12.0F);
        if (data.isReinforced()) {
            bonusDamage += 2.0F;
        }

        // HARD ANTI-RECURSION INVARIANT: clear burn & set cooldown BEFORE applying any damage!
        data.setTicksRemaining(0);
        data.setReinforced(false);
        data.setBurstCooldown(BURST_COOLDOWN_TICKS);
        syncToTracking(target, data, true);

        double radius = isStandingOnSoulSoil(target) ? SOUL_SOIL_BURST_RADIUS : BASE_BURST_RADIUS;

        // Instant burst damage to primary target
        target.hurt(ModDamageTypes.soulBurn(level, direct, attacker), bonusDamage);

        // Visual & audio shockwave
        level.playSound(null, target.getX(), target.getY() + 0.5, target.getZ(),
                SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE, 1.2F, 1.35F);
        level.playSound(null, target.getX(), target.getY() + 0.5, target.getZ(),
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.55F, 1.6F);

        double cx = target.getX();
        double cy = target.getY() + target.getBbHeight() * 0.5;
        double cz = target.getZ();
        int count = radius > BASE_BURST_RADIUS ? 42 : 28;
        for (int i = 0; i < count; i++) {
            double angle = (Math.PI * 2.0 * i) / count;
            double speed = 0.22 + (i % 3) * 0.08;
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, cx, cy, cz, 1,
                    Math.cos(angle) * speed, 0.08, Math.sin(angle) * speed, 0.15);
        }
        level.sendParticles(ParticleTypes.SOUL, cx, cy, cz, 12, 0.5, 0.4, 0.5, 0.08);

        // Non-destructive AoE spread (never griefs blocks or items)
        AABB box = target.getBoundingBox().inflate(radius);
        List<LivingEntity> neighbors = level.getEntitiesOfClass(LivingEntity.class, box, candidate -> {
            if (candidate == target || !candidate.isAlive()) return false;
            if (attacker != null && candidate == attacker) return false;
            if (attacker != null && candidate.isAlliedTo(attacker)) return false;
            if (candidate instanceof TamableAnimal pet && attacker != null && attacker.getUUID().equals(pet.getOwnerUUID())) {
                return false;
            }
            return candidate.distanceToSqr(target) <= radius * radius;
        });

        for (LivingEntity neighbor : neighbors) {
            SoulBurnData nData = neighbor.getData(ModAttachments.SOUL_BURN.get());
            if (nData.getBurstCooldown() == 0) {
                neighbor.hurt(ModDamageTypes.soulBurn(level, direct, attacker), 4.0F);
                applySoulBurn(neighbor, 100, false);
            }
        }
        return true;
    }

    public static void syncToTracking(Entity entity, SoulBurnData data, boolean force) {
        if (entity.level().isClientSide) return;
        if (force || data.needsSync()) {
            data.markSynced();
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                    entity,
                    new SyncSoulBurnPayload(entity.getId(), data.getTicksRemaining(), data.isSoulArrow())
            );
        }
    }

    public static void syncToPlayer(ServerPlayer player, Entity target) {
        if (!target.hasData(ModAttachments.SOUL_BURN.get())) return;
        SoulBurnData data = target.getData(ModAttachments.SOUL_BURN.get());
        if (data.getTicksRemaining() > 0 || data.isSoulArrow()) {
            PacketDistributor.sendToPlayer(player,
                    new SyncSoulBurnPayload(target.getId(), data.getTicksRemaining(), data.isSoulArrow()));
        }
    }

    private SoulBurnHelper() {}
}
