package com.soulfire.entity;

import com.soulfire.registry.ModEntities;
import com.soulfire.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Eye of Soul Entity (引魂之眼): floats smoothly toward a Crying Soul Tower, Ruined Portal,
 * or the player's last death point, then drops itself (80% survive) or shatters in blue wisps.
 */
public class EyeOfSoulEntity extends Entity implements ItemSupplier {
    private double tx;
    private double ty;
    private double tz;
    private int life;
    private boolean surviveAfterDeath;

    public EyeOfSoulEntity(EntityType<? extends EyeOfSoulEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public EyeOfSoulEntity(Level level, double x, double y, double z) {
        this(ModEntities.EYE_OF_SOUL.get(), level);
        this.setPos(x, y, z);
    }

    public void signalTo(BlockPos pos) {
        double dx = pos.getX() + 0.5 - this.getX();
        double dz = pos.getZ() + 0.5 - this.getZ();
        double dist = Math.hypot(dx, dz);
        if (dist > 12.0) {
            this.tx = this.getX() + dx / dist * 12.0;
            this.tz = this.getZ() + dz / dist * 12.0;
            this.ty = this.getY() + 8.0;
        } else {
            this.tx = pos.getX() + 0.5;
            this.ty = pos.getY() + 1.5;
            this.tz = pos.getZ() + 0.5;
        }
        this.life = 0;
        this.surviveAfterDeath = this.random.nextFloat() < 0.80F;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public ItemStack getItem() {
        return new ItemStack(ModItems.EYE_OF_SOUL.get());
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 vel = this.getDeltaMovement();
        double nx = this.getX() + vel.x;
        double ny = this.getY() + vel.y;
        double nz = this.getZ() + vel.z;

        if (!this.level().isClientSide) {
            double dx = this.tx - nx;
            double dz = this.tz - nz;
            float horiz = (float) Math.hypot(dx, dz);
            float yaw = (float) Mth.atan2(dz, dx);
            double speed = Mth.lerp(0.0025, vel.horizontalDistance(), horiz);
            double vy = vel.y;
            if (horiz < 1.0F) {
                speed *= 0.8;
                vy *= 0.8;
            }
            int dirY = this.getY() < this.ty ? 1 : -1;
            vel = new Vec3(Math.cos(yaw) * speed, vy + ((double) dirY - vy) * 0.015, Math.sin(yaw) * speed);
            this.setDeltaMovement(vel);
        }

        this.setPos(nx, ny, nz);

        if (this.level().isClientSide) {
            this.level().addParticle(ParticleTypes.SOUL_FIRE_FLAME, nx, ny, nz, 0, 0.01, 0);
            if (this.tickCount % 3 == 0) {
                this.level().addParticle(ParticleTypes.FALLING_OBSIDIAN_TEAR, nx, ny, nz, 0, -0.02, 0);
            }
        } else {
            this.life++;
            if (this.life > 80 && this.level() instanceof ServerLevel sl) {
                sl.playSound(null, blockPosition(), SoundEvents.ENDER_EYE_DEATH, SoundSource.NEUTRAL, 0.9F, 1.35F);
                sl.sendParticles(ParticleTypes.SOUL, getX(), getY(), getZ(), 14, 0.25, 0.25, 0.25, 0.04);
                if (this.surviveAfterDeath) {
                    sl.addFreshEntity(new ItemEntity(sl, getX(), getY(), getZ(), new ItemStack(ModItems.EYE_OF_SOUL.get())));
                } else {
                    sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY(), getZ(), 20, 0.35, 0.35, 0.35, 0.08);
                }
                discard();
            }
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        tx = tag.getDouble("TX");
        ty = tag.getDouble("TY");
        tz = tag.getDouble("TZ");
        life = tag.getInt("Life");
        surviveAfterDeath = tag.getBoolean("Survive");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putDouble("TX", tx);
        tag.putDouble("TY", ty);
        tag.putDouble("TZ", tz);
        tag.putInt("Life", life);
        tag.putBoolean("Survive", surviveAfterDeath);
    }
}
