package com.soulfire.entity;

import com.soulfire.registry.ModEntities;
import com.soulfire.registry.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Soul Flare Rocket Entity (灵魂烟花侦察弹): rises skyward, detonates in a brilliant
 * cyan ring and reveals all hostile mobs in a 32-block radius below with Glowing (12s).
 */
public class SoulFlareEntity extends Entity implements ItemSupplier {
    private static final int FUSE_TICKS = 30;
    private int age = 0;

    public SoulFlareEntity(EntityType<? extends SoulFlareEntity> type, Level level) {
        super(type, level);
    }

    public SoulFlareEntity(Level level, LivingEntity launcher) {
        this(ModEntities.SOUL_FLARE.get(), level);
        this.setDeltaMovement(
                launcher.getLookAngle().x * 0.15,
                0.75,
                launcher.getLookAngle().z * 0.15
        );
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public ItemStack getItem() {
        return new ItemStack(ModItems.SOUL_FLARE_ROCKET.get());
    }

    @Override
    public void tick() {
        super.tick();
        age++;
        move(MoverType.SELF, getDeltaMovement());

        if (level().isClientSide) {
            level().addParticle(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY(), getZ(), 0, -0.05, 0);
            return;
        }

        if (!(level() instanceof ServerLevel sl)) return;
        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY(), getZ(), 2, 0.05, 0.05, 0.05, 0.02);

        if (age >= FUSE_TICKS || verticalCollision) {
            detonate(sl);
            discard();
        }
    }

    private void detonate(ServerLevel sl) {
        sl.playSound(null, blockPosition(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.PLAYERS, 2.5F, 1.15F);
        sl.playSound(null, blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.6F, 1.25F);

        // Luminous cyan flare ring in the sky
        for (int i = 0; i < 48; i++) {
            double angle = (Math.PI * 2.0 * i) / 48.0;
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    getX() + Math.cos(angle) * 2.5, getY(), getZ() + Math.sin(angle) * 2.5,
                    1, Math.cos(angle) * 0.35, 0.05, Math.sin(angle) * 0.35, 0.2);
        }
        sl.sendParticles(ParticleTypes.SOUL, getX(), getY(), getZ(), 24, 1.5, 1.0, 1.5, 0.08);

        // Reveal all hostile mobs within 32m horizontally & 40m below
        AABB scanBox = new AABB(getX() - 32, getY() - 40, getZ() - 32,
                getX() + 32, getY() + 16, getZ() + 32);
        List<LivingEntity> hostiles = sl.getEntitiesOfClass(LivingEntity.class, scanBox,
                e -> e.isAlive() && e instanceof Enemy);
        for (LivingEntity mob : hostiles) {
            mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 240, 0, false, true, true));
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    mob.getX(), mob.getY() + mob.getBbHeight() + 0.3, mob.getZ(),
                    4, 0.2, 0.1, 0.2, 0.02);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        age = tag.getInt("Age");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Age", age);
    }
}
