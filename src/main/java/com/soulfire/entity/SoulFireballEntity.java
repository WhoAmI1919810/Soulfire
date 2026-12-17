package com.soulfire.entity;

import com.soulfire.network.SoulBurstVfxPayload;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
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
    private boolean bossHoming = false;
    private double homingSpeed = 0.52;
    private int lifeTicks = 0;
    private int bonusSoulBurnStacks = 0;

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

    public int getBonusSoulBurnStacks() {
        return bonusSoulBurnStacks;
    }

    public void setBonusSoulBurnStacks(int bonusStacks) {
        this.bonusSoulBurnStacks = Math.max(0, bonusStacks);
    }

    /** Configures slow, clearly readable Boss homing fireballs (melee-deflectable back into the Boss). */
    public void setBossHoming(boolean homing, double speed) {
        this.bossHoming = homing;
        this.homingSpeed = Math.max(0.35, speed);
        Vec3 dir = getDeltaMovement();
        if (dir.lengthSqr() > 1e-6) {
            setDeltaMovement(dir.normalize().scale(this.homingSpeed));
        }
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
            this.bossHoming = false;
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

        // Gentle homing during first 40 ticks for Boss fireballs (easy to read, sidestep, or melee-deflect!)
        if (!level().isClientSide && bossHoming && !deflected && lifeTicks <= 40 && level() instanceof ServerLevel sl) {
            net.minecraft.world.entity.player.Player nearest = sl.getNearestPlayer(this, 24.0);
            if (nearest != null && nearest.isAlive() && !nearest.isCreative() && !nearest.isSpectator()) {
                Vec3 toPlayer = nearest.getEyePosition().subtract(0.0, 0.35, 0.0).subtract(position());
                if (toPlayer.lengthSqr() > 1e-4) {
                    Vec3 cur = getDeltaMovement().normalize();
                    Vec3 steered = cur.lerp(toPlayer.normalize(), 0.055).normalize();
                    setDeltaMovement(steered.scale(homingSpeed));
                }
            }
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
    protected boolean canHitEntity(Entity target) {
        if (target instanceof SoulLanternEntity lantern) {
            Entity owner = getOwner();
            // Player/allied Soul Fireballs pass through deployed Soul Lanterns; hostile fireballs hit Soul Lure lanterns!
            if (owner instanceof net.minecraft.world.entity.player.Player) return false;
            if (!lantern.hasSoulLure()) return false;
        }
        return super.canHitEntity(target);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (!(level() instanceof ServerLevel sl)) return;
        Entity hit = result.getEntity();
        Entity owner = getOwner();

        boolean bursted = false;
        if (hit instanceof LivingEntity target) {
            if (target instanceof SoulBlazeEntity blaze && deflected) {
                blaze.onDeflectedFireballHit(owner);
                target.hurt(ModDamageTypes.soulBurn(sl, this, owner), 10.0F);
                SoulBurnHelper.applySoulBurnAndFire(target, 140, 2 + bonusSoulBurnStacks, true);
            } else if (target instanceof SoulSovereignEntity boss && deflected) {
                boss.onDeflectedFireballHit(owner);
                target.hurt(ModDamageTypes.soulBurn(sl, this, owner), 10.0F);
            } else if (bossHoming && !deflected) {
                // Slow Boss homing fireball: applies +1 Soul Burn (never auto-bursts player without Boss telegraph!)
                target.hurt(ModDamageTypes.soulBurn(sl, this, owner), 5.0F);
                SoulBurnHelper.addSoulBurnStacks(target, 140, 1);
            } else {
                boolean wasBurning = SoulBurnHelper.hasSoulBurn(target);
                target.hurt(ModDamageTypes.soulBurn(sl, this, owner), deflected ? 8.0F : 5.0F);
                if (wasBurning) {
                    bursted = SoulBurnHelper.triggerSoulBurst(target, this, owner);
                } else {
                    int stacks = (deflected ? 2 : 1) + bonusSoulBurnStacks;
                    SoulBurnHelper.applySoulBurnAndFire(target, 120, stacks, deflected || stacks >= 2);
                }
            }
        }

        // Do not re-ignite entities whose Soul Burn was just cleared by Soul Burst!
        if (!bursted) {
            spawnImpactEmberPatch(sl, result.getLocation());
        }
        discard();
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (!(level() instanceof ServerLevel sl)) return;
        if (sl.getBlockState(result.getBlockPos()).is(Blocks.TNT)) {
            LivingEntity igniter = getOwner() instanceof LivingEntity l ? l : null;
            SoulBurnHelper.igniteSoulTnt(sl, result.getBlockPos(), igniter);
            discard();
            return;
        }
        spawnImpactEmberPatch(sl, result.getLocation());
        discard();
    }

    private void spawnImpactEmberPatch(ServerLevel sl, Vec3 center) {
        sl.playSound(null, center.x, center.y, center.z, SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE, 0.95F, 1.35F);
        sl.playSound(null, center.x, center.y, center.z, SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.HOSTILE, 0.55F, 1.25F);
        // Non-destructive splash Soul Fire in small 2.0m patch
        AABB splash = new AABB(center, center).inflate(2.0);
        Entity owner = getOwner();
        List<LivingEntity> nearby = sl.getEntitiesOfClass(LivingEntity.class, splash,
                e -> !(e instanceof SoulLanternEntity) && e.isAlive() && e != owner && (owner == null || !e.isAlliedTo(owner)));
        List<Vec3> arcs = new ArrayList<>();
        for (LivingEntity victim : nearby) {
            SoulBurnHelper.applySoulFire(victim, 80, false);
            if (arcs.size() < 8) {
                arcs.add(new Vec3(victim.getX(), victim.getY() + victim.getBbHeight() * 0.5, victim.getZ()));
            }
        }
        PacketDistributor.sendToPlayersNear(sl, null, center.x, center.y, center.z, 48.0,
                new SoulBurstVfxPayload(center.x, center.y + 0.1, center.z, 2.0F, SoulBurstVfxPayload.STYLE_FIREBALL_IMPACT, arcs));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        deflected = tag.getBoolean("Deflected");
        bossHoming = tag.getBoolean("BossHoming");
        if (tag.contains("HomingSpeed")) homingSpeed = tag.getDouble("HomingSpeed");
        lifeTicks = tag.getInt("Life");
        bonusSoulBurnStacks = Math.max(0, tag.getInt("BonusSoulBurnStacks"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Deflected", deflected);
        if (bossHoming) {
            tag.putBoolean("BossHoming", true);
            tag.putDouble("HomingSpeed", homingSpeed);
        }
        tag.putInt("Life", lifeTicks);
        if (bonusSoulBurnStacks > 0) {
            tag.putInt("BonusSoulBurnStacks", bonusSoulBurnStacks);
        }
    }
}
