package com.soulfire.entity;

import com.soulfire.network.SoulBurstVfxPayload;
import com.soulfire.registry.ModDamageTypes;
import com.soulfire.registry.ModEntities;
import com.soulfire.soul.SoulBurnHelper;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Dark Soul Core (暗魂核): fragile floating dark-purple hostile mini-lantern summoned in Phase 2.
 * Visually dark crying-obsidian & magenta-violet (#B84BFF / #E63E86) — never confused with player's cyan lantern.
 * Orbits the Soul Sovereign, slowly chipping back brittleness or firing slow Soul Burn bolts.
 * When destroyed or detonated via Soul Burst / Soul TNT, backfires Soul Burst damage onto the Boss
 * and drops 2–3 Soul Embers to refill the player's Soul Lantern!
 */
public class DarkSoulCoreEntity extends Monster {
    @Nullable
    private UUID bossUuid;
    private float orbitAngle;
    private int actionCooldown = 60;
    private int lifeTicks = 0;
    private boolean chainExploded = false;

    public DarkSoulCoreEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
        this.xpReward = 4;
        this.orbitAngle = this.random.nextFloat() * ((float) Math.PI * 2.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 10.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    public void bindBoss(SoulSovereignEntity boss, float startAngle) {
        this.bossUuid = boss.getUUID();
        this.orbitAngle = startAngle;
    }

    @Nullable
    public SoulSovereignEntity findBoss(ServerLevel sl) {
        if (bossUuid != null && sl.getEntity(bossUuid) instanceof SoulSovereignEntity b && b.isAlive()) {
            return b;
        }
        List<SoulSovereignEntity> nearby = sl.getEntitiesOfClass(SoulSovereignEntity.class,
                getBoundingBox().inflate(36.0), SoulSovereignEntity::isAlive);
        return nearby.isEmpty() ? null : nearby.getFirst();
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public void travel(Vec3 travelVector) {
        if (this.isControlledByLocalInstance() || !this.level().isClientSide) {
            this.move(net.minecraft.world.entity.MoverType.SELF, this.getDeltaMovement());
            this.setDeltaMovement(this.getDeltaMovement().scale(0.90));
        }
        this.calculateEntityAnimation(false);
    }

    @Override
    public boolean isAlliedTo(Entity entity) {
        if (entity instanceof SoulSovereignEntity
                || entity instanceof DarkSoulCoreEntity
                || entity instanceof SovereignLanternEntity) {
            return true;
        }
        if (entity instanceof CinderedSkeletonEntity sk && sk.isBossMinion()) return true;
        if (entity instanceof SoulBlazeEntity bl && bl.isBossMinion()) return true;
        return super.isAlliedTo(entity);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (tickCount % 3 == 0) {
                level().addParticle(ParticleTypes.WITCH,
                        getX() + (random.nextDouble() - 0.5) * 0.4,
                        getY() + 0.45 + (random.nextDouble() - 0.5) * 0.3,
                        getZ() + (random.nextDouble() - 0.5) * 0.4,
                        0.0, 0.02, 0.0);
            }
            if (tickCount % 5 == 0) {
                level().addParticle(ParticleTypes.REVERSE_PORTAL,
                        getX() + (random.nextDouble() - 0.5) * 0.45,
                        getY() + 0.4,
                        getZ() + (random.nextDouble() - 0.5) * 0.45,
                        0.0, 0.03, 0.0);
            }
            return;
        }

        if (!(level() instanceof ServerLevel sl)) return;
        lifeTicks++;
        if (lifeTicks > 600) {
            discard();
            return;
        }

        SoulSovereignEntity boss = findBoss(sl);
        if (boss == null) {
            // Dissipate cleanly if Boss died
            discard();
            return;
        }

        // Smooth orbital hover 3.8 blocks around the Boss
        orbitAngle += 0.045F;
        double desiredX = boss.getX() + Math.cos(orbitAngle) * 3.8;
        double desiredY = boss.getY() + 1.55 + Math.sin(lifeTicks * 0.12) * 0.35;
        double desiredZ = boss.getZ() + Math.sin(orbitAngle) * 3.8;
        Vec3 move = new Vec3(desiredX - getX(), desiredY - getY(), desiredZ - getZ()).scale(0.14);
        this.setDeltaMovement(move);
        this.hasImpulse = true;

        if (actionCooldown > 0) {
            actionCooldown--;
            return;
        }

        // Every ~4s: either patch 1 brittleness on Boss (if damaged & not exposed) or fire slow Soul Burn orb at player
        if (boss.canRepairBrittleness()) {
            boss.repairBrittleness(1);
            actionCooldown = 85;
            Vec3 from = position().add(0, 0.45, 0);
            Vec3 to = boss.position().add(0, 1.5, 0);
            for (int i = 1; i <= 8; i++) {
                Vec3 p = from.lerp(to, i / 8.0);
                sl.sendParticles(ParticleTypes.WITCH, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.01);
            }
            sl.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 0.7F, 0.75F);
            return;
        }

        Player target = sl.getNearestPlayer(this, 22.0);
        if (target != null && target.isAlive() && !target.isCreative() && !target.isSpectator() && hasLineOfSight(target)) {
            Vec3 origin = position().add(0, 0.45, 0);
            Vec3 dir = target.getEyePosition().subtract(0, 0.35, 0).subtract(origin);
            SoulFireballEntity orb = new SoulFireballEntity(sl, this, dir);
            orb.setPos(origin.x, origin.y, origin.z);
            orb.setBossHoming(true, 0.46);
            sl.addFreshEntity(orb);
            sl.playSound(null, blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 0.65F, 1.35F);
            actionCooldown = 80;
        } else {
            actionCooldown = 30;
        }
    }

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide && level() instanceof ServerLevel sl && !chainExploded) {
            chainExploded = true;
            boolean burstKill = ModDamageTypes.isSoulDamage(source) || SoulBurnHelper.hasSoulBurn(this);
            Entity killer = source.getEntity();
            triggerBackfire(sl, killer, burstKill);
        }
        super.die(source);
    }

    private void triggerBackfire(ServerLevel sl, @Nullable Entity killer, boolean boosted) {
        SoulSovereignEntity boss = findBoss(sl);
        double cx = getX(), cy = getY() + 0.45, cz = getZ();

        // Drop 4–5 Soul Embers to keep player's Soul Lantern fueled during the Boss fight!
        int embers = boosted ? 5 : 4;
        for (int i = 0; i < embers; i++) {
            SoulEmberEntity ember = new SoulEmberEntity(sl,
                    cx + (sl.random.nextDouble() - 0.5) * 0.5,
                    cy,
                    cz + (sl.random.nextDouble() - 0.5) * 0.5);
            ember.setDeltaMovement(
                    (sl.random.nextDouble() - 0.5) * 0.16,
                    0.14 + sl.random.nextDouble() * 0.08,
                    (sl.random.nextDouble() - 0.5) * 0.16
            );
            sl.addFreshEntity(ember);
        }

        // Chain backfire onto Boss if within 9 blocks!
        if (boss != null && boss.distanceToSqr(this) <= 81.0) {
            float dmg = boosted ? 10.0F : 6.0F;
            boss.hurt(ModDamageTypes.soulBurst(sl, this, killer), dmg);
            boss.onSoulBurstHit(boosted ? 2 : 1, false);
            PacketDistributor.sendToPlayersNear(sl, null, cx, cy, cz, 56.0,
                    new SoulBurstVfxPayload(cx, cy, cz, 4.2F, SoulBurstVfxPayload.STYLE_BURST,
                            List.of(boss.position().add(0, 1.5, 0))));
        } else {
            PacketDistributor.sendToPlayersNear(sl, null, cx, cy, cz, 48.0,
                    new SoulBurstVfxPayload(cx, cy, cz, 3.0F, SoulBurstVfxPayload.STYLE_SHATTER, List.of()));
        }
        sl.playSound(null, cx, cy, cz, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE, 1.1F, 1.25F);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.AMETHYST_BLOCK_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.LANTERN_BREAK;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (bossUuid != null) tag.putUUID("Boss", bossUuid);
        tag.putFloat("Orbit", orbitAngle);
        tag.putInt("Life", lifeTicks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("Boss")) bossUuid = tag.getUUID("Boss");
        orbitAngle = tag.getFloat("Orbit");
        lifeTicks = tag.getInt("Life");
    }
}
