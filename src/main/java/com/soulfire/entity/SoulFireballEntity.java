package com.soulfire.entity;

import com.soulfire.registry.ModDamageTypes;
import com.soulfire.registry.ModEntities;
import com.soulfire.registry.ModItems;
import com.soulfire.soul.SoulBurnHelper;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Soul Fireball (灵魂火焰弹):
 * - Non-destructive (never breaks blocks or starts block fires).
 * - Deflectable by player melee attack!
 * - Applies Soul Burn (120t) AND triggers Soul Burst if target is already Soul Burning.
 * - Shatters Soul Blaze shield on deflected hit!
 */
public class SoulFireballEntity extends Projectile implements ItemSupplier {
    private boolean deflected = false;
    private int lifeTicks = 0;

    public SoulFireballEntity(EntityType<? extends SoulFireballEntity> type, Level level) {
        super(type, level);
    }

    public SoulFireballEntity(Level level, LivingEntity shooter, Vec3 direction) {
        this(ModEntities.SOUL_FIREBALL.get(), level);
        this.setOwner(shooter);
        Vec3 norm = direction.lengthSqr() > 1e-6 ? direction.normalize() : new Vec3(0, 0, 1);
        this.setDeltaMovement(norm.scale(1.05));
    }

    public SoulFireballEntity(Level level, double x, double y, double z, Vec3 direction) {
        this(ModEntities.SOUL_FIREBALL.get(), level);
        this.setPos(x, y, z);
        Vec3 norm = direction.lengthSqr() > 1e-6 ? direction.normalize() : new Vec3(0, 0, 1);
        this.setDeltaMovement(norm.scale(1.05));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public ItemStack getItem() {
        return new ItemStack(ModItems.SOUL_FIRE_CHARGE.get());
    }

    public boolean isDeflected() {
        return deflected;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public float getPickRadius() {
        return 0.75F;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.isInvulnerableTo(source)) return false;
        this.markHurt();
        Entity attacker = source.getEntity();
        if (attacker != null && !level().isClientSide) {
            Vec3 reflect = attacker.getLookAngle().normalize().scale(1.35);
            this.setDeltaMovement(reflect);
            this.setOwner(attacker);
            this.deflected = true;
            this.lifeTicks = 0;
            level().playSound(null, blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.9F, 1.4F);
            if (level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY(), getZ(), 10, 0.2, 0.2, 0.2, 0.06);
            }
            return true;
        }
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        lifeTicks++;
        if (lifeTicks > 140) {
            discard();
            return;
        }

        HitResult hitResult = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hitResult.getType() != HitResult.Type.MISS) {
            onHit(hitResult);
            return;
        }

        Vec3 motion = getDeltaMovement();
        setPos(getX() + motion.x, getY() + motion.y, getZ() + motion.z);

        if (level().isClientSide) {
            level().addParticle(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 0.1, getZ(), 0, 0.01, 0);
            if (lifeTicks % 3 == 0) {
                level().addParticle(ParticleTypes.SOUL, getX(), getY() + 0.1, getZ(), 0, 0.01, 0);
            }
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (!(level() instanceof ServerLevel sl)) return;
        Entity hit = result.getEntity();
        Entity owner = getOwner();

        if (hit instanceof LivingEntity target) {
            if (target instanceof SoulBlazeEntity blaze && deflected) {
                blaze.onDeflectedFireballHit(owner);
                target.hurt(ModDamageTypes.soulBurn(sl, this, owner), 10.0F);
                SoulBurnHelper.applySoulBurn(target, 140, true);
            } else {
                boolean wasBurning = SoulBurnHelper.isSoulBurning(target);
                target.hurt(ModDamageTypes.soulBurn(sl, this, owner), deflected ? 8.0F : 5.0F);
                if (wasBurning) {
                    SoulBurnHelper.triggerSoulBurst(target, this, owner);
                } else {
                    SoulBurnHelper.applySoulBurn(target, 120, deflected);
                }
            }
        }

        spawnImpactEmberPatch(sl, result.getLocation());
        discard();
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (!(level() instanceof ServerLevel sl)) return;
        spawnImpactEmberPatch(sl, result.getLocation());
        discard();
    }

    private void spawnImpactEmberPatch(ServerLevel sl, Vec3 center) {
        sl.playSound(null, center.x, center.y, center.z, SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE, 0.9F, 1.3F);
        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, center.x, center.y + 0.15, center.z, 22, 0.65, 0.25, 0.65, 0.05);
        // Non-destructive splash Soul Burn in small 2.0m patch
        AABB splash = new AABB(center, center).inflate(2.0);
        Entity owner = getOwner();
        List<LivingEntity> nearby = sl.getEntitiesOfClass(LivingEntity.class, splash,
                e -> e.isAlive() && e != owner && (owner == null || !e.isAlliedTo(owner)));
        for (LivingEntity victim : nearby) {
            SoulBurnHelper.applySoulBurn(victim, 80, false);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        deflected = tag.getBoolean("Deflected");
        lifeTicks = tag.getInt("Life");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Deflected", deflected);
        tag.putInt("Life", lifeTicks);
    }
}
