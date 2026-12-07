package com.soulfire.entity;

import com.soulfire.network.SoulBurstVfxPayload;
import com.soulfire.registry.ModDamageTypes;
import com.soulfire.soul.SoulBurnHelper;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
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
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Giant Sovereign Lantern (巨型紫灯 · ~24 HP): Boss Phase-2 deployable dark-purple nuke lantern.
 * Charges over 100 ticks (5.0s) with pulsing dark-violet/magenta (#B84BFF / #E63E86) shockwave rings.
 * Counterplays:
 *  1) Hide behind any arena stone pillar: uses vanilla {@link Explosion#getSeenPercent} -> 0 damage behind cover!
 *  2) Break it (24 HP) before 5.0s -> harmless shatter + 4 Soul Embers!
 *  3) Detonate a Soul TNT beside it -> instant counter-explosion backfiring 24 Soul Burst damage onto Boss
 *     + immediately shatters Boss Soul Carapace into 6.5s Exposed stagger + drops 5 Soul Embers!
 * Always 0 block destruction!
 */
public class SovereignLanternEntity extends Monster {
    public static final int CHARGE_DURATION = 100; // 5.0 seconds
    public static final double BLAST_RADIUS = 18.0;

    private static final EntityDataAccessor<Integer> DATA_CHARGE_TICKS =
            SynchedEntityData.defineId(SovereignLanternEntity.class, EntityDataSerializers.INT);

    @Nullable
    private UUID bossUuid;
    private boolean resolved = false;

    public SovereignLanternEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
        this.xpReward = 8;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.ARMOR, 2.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_CHARGE_TICKS, 0);
    }

    public int getChargeTicks() {
        return this.entityData.get(DATA_CHARGE_TICKS);
    }

    public float getChargeProgress() {
        return Math.min(1.0F, Math.max(0.0F, getChargeTicks() / (float) CHARGE_DURATION));
    }

    public void bindBoss(SoulSovereignEntity boss) {
        this.bossUuid = boss.getUUID();
    }

    @Nullable
    public SoulSovereignEntity findBoss(ServerLevel sl) {
        if (bossUuid != null && sl.getEntity(bossUuid) instanceof SoulSovereignEntity b && b.isAlive()) {
            return b;
        }
        List<SoulSovereignEntity> nearby = sl.getEntitiesOfClass(SoulSovereignEntity.class,
                getBoundingBox().inflate(40.0), SoulSovereignEntity::isAlive);
        return nearby.isEmpty() ? null : nearby.getFirst();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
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
        this.setDeltaMovement(Vec3.ZERO);

        if (level().isClientSide) {
            float prog = getChargeProgress();
            int freq = prog > 0.65F ? 1 : 2;
            if (tickCount % freq == 0) {
                double ang = random.nextDouble() * Math.PI * 2.0;
                double r = 0.55 + (1.0 - prog) * 1.1;
                level().addParticle(ParticleTypes.WITCH,
                        getX() + Math.cos(ang) * r,
                        getY() + 0.85 + (random.nextDouble() - 0.5) * 0.7,
                        getZ() + Math.sin(ang) * r,
                        -Math.cos(ang) * 0.05, 0.02, -Math.sin(ang) * 0.05);
                level().addParticle(ParticleTypes.REVERSE_PORTAL,
                        getX() + (random.nextDouble() - 0.5) * 0.8,
                        getY() + 0.9,
                        getZ() + (random.nextDouble() - 0.5) * 0.8,
                        0.0, 0.05, 0.0);
            }
            return;
        }

        if (!(level() instanceof ServerLevel sl) || resolved) return;

        SoulSovereignEntity boss = findBoss(sl);
        if (boss == null) {
            resolved = true;
            discard();
            return;
        }

        int next = getChargeTicks() + 1;
        this.entityData.set(DATA_CHARGE_TICKS, next);

        // Escalating audible charge telegraph every 10 ticks (5s countdown)
        if (next == 1 || next % 10 == 0) {
            float pitch = 0.65F + (next / (float) CHARGE_DURATION) * 1.15F;
            sl.playSound(null, blockPosition(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.HOSTILE, 1.35F, pitch);
            if (next >= 70) {
                sl.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.25F, pitch + 0.25F);
            }
        }

        if (next >= CHARGE_DURATION) {
            detonateHostilePurpleNova(sl, boss);
        }
    }

    /**
     * Triggered when a player's Soul TNT detonates within 8m of this charging Giant Purple Lantern!
     * Instantly counter-blasts the lantern, canceling its nuke, dealing heavy Soul Burst backfire onto the Boss,
     * and forcing an immediate 6.5s Exposed stagger!
     */
    public void triggerSoulTntCounterBlast(ServerLevel sl, @Nullable Entity igniter) {
        if (resolved || !this.isAlive()) return;
        resolved = true;

        double cx = getX(), cy = getY() + 0.9, cz = getZ();
        SoulSovereignEntity boss = findBoss(sl);
        List<Vec3> arcs = new ArrayList<>();

        if (boss != null && boss.isAlive()) {
            arcs.add(boss.position().add(0, 1.6, 0));
            // Bypass i-frames so TNT + counter-blast always lands cleanly
            if (boss.invulnerableTime > 0) {
                boss.invulnerableTime = 0;
            }
            boss.hurt(ModDamageTypes.soulBurst(sl, this, igniter), 24.0F);
            boss.onSoulBurstHit(4, true); // Guaranteed instant carapace shatter & 6.5s Exposed stagger!
        }

        spawnEmbers(sl, cx, cy, cz, 8);

        sl.playSound(null, cx, cy, cz, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.2F, 0.95F);
        sl.playSound(null, cx, cy, cz, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.6F, 1.15F);
        sl.playSound(null, cx, cy, cz, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.5F, 1.45F);
        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, cx, cy, cz, 45, 1.2, 1.0, 1.2, 0.16);
        sl.sendParticles(ParticleTypes.WITCH, cx, cy, cz, 32, 1.0, 0.8, 1.0, 0.14);

        PacketDistributor.sendToPlayersNear(sl, null, cx, cy, cz, 64.0,
                new SoulBurstVfxPayload(cx, cy, cz, 8.5F, SoulBurstVfxPayload.STYLE_SUPER_BURST, arcs));
        discard();
    }

    private void detonateHostilePurpleNova(ServerLevel sl, @Nullable SoulSovereignEntity boss) {
        if (resolved) return;
        resolved = true;

        Vec3 center = new Vec3(getX(), getY() + 0.95, getZ());
        double radiusSqr = BLAST_RADIUS * BLAST_RADIUS;
        AABB box = new AABB(center, center).inflate(BLAST_RADIUS + 1.0);

        List<LivingEntity> targets = sl.getEntitiesOfClass(LivingEntity.class, box, e -> {
            if (!e.isAlive() || e.isSpectator()) return false;
            if (e instanceof Player p && p.isCreative()) return false;
            if (isAlliedTo(e)) return false;
            return e.distanceToSqr(center) <= radiusSqr;
        });

        DamageSource dmgSrc = ModDamageTypes.soulBurst(sl, this, boss != null ? boss : this);
        List<Vec3> struck = new ArrayList<>();

        for (LivingEntity victim : targets) {
            // Core tactical mechanic: vanilla Explosion.getSeenPercent!
            // Standing behind any 2x2 arena blackstone pillar yields seen == 0.0 -> COMPLETE IMMUNITY!
            float seen = Explosion.getSeenPercent(center, victim);
            if (seen <= 0.02F) continue;

            double dist = Math.sqrt(victim.distanceToSqr(center));
            double falloff = Math.max(0.35, 1.0 - (dist / BLAST_RADIUS) * 0.55);
            float dmg = (float) (18.0 * seen * falloff);

            if (victim.hurt(dmgSrc, dmg)) {
                SoulBurnHelper.addSoulBurnStacks(victim, 140, 1);
                double dx = victim.getX() - center.x;
                double dz = victim.getZ() - center.z;
                double len = Math.max(0.01, Math.hypot(dx, dz));
                double push = 0.85 * seen * (1.0 - victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
                victim.push((dx / len) * push, 0.32 * seen, (dz / len) * push);
                victim.hurtMarked = true;
                if (struck.size() < 12) {
                    struck.add(victim.position().add(0, victim.getBbHeight() * 0.5, 0));
                }
            }
        }

        // 0 block destruction! Pure dark-purple/magenta non-destructive shockwave
        sl.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3.2F, 0.62F);
        sl.playSound(null, center.x, center.y, center.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 1.2F, 0.72F);
        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z, 1, 0, 0, 0, 0);
        sl.sendParticles(ParticleTypes.WITCH, center.x, center.y, center.z, 55, 2.2, 1.2, 2.2, 0.16);
        sl.sendParticles(ParticleTypes.REVERSE_PORTAL, center.x, center.y, center.z, 45, 2.0, 1.2, 2.0, 0.2);

        PacketDistributor.sendToPlayersNear(sl, null, center.x, center.y, center.z, 64.0,
                new SoulBurstVfxPayload(center.x, center.y, center.z, (float) BLAST_RADIUS,
                        SoulBurstVfxPayload.STYLE_PURPLE_NOVA, struck));

        discard();
    }

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide && level() instanceof ServerLevel sl && !resolved) {
            resolved = true;
            spawnEmbers(sl, getX(), getY() + 0.9, getZ(), 6);
            sl.playSound(null, blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.2F, 1.25F);
            PacketDistributor.sendToPlayersNear(sl, null, getX(), getY() + 0.9, getZ(), 48.0,
                    new SoulBurstVfxPayload(getX(), getY() + 0.9, getZ(), 3.6F, SoulBurstVfxPayload.STYLE_SHATTER, List.of()));
        }
        super.die(source);
    }

    private static void spawnEmbers(ServerLevel sl, double x, double y, double z, int count) {
        for (int i = 0; i < count; i++) {
            SoulEmberEntity ember = new SoulEmberEntity(sl,
                    x + (sl.random.nextDouble() - 0.5) * 0.8,
                    y,
                    z + (sl.random.nextDouble() - 0.5) * 0.8);
            ember.setDeltaMovement(
                    (sl.random.nextDouble() - 0.5) * 0.2,
                    0.16 + sl.random.nextDouble() * 0.1,
                    (sl.random.nextDouble() - 0.5) * 0.2
            );
            sl.addFreshEntity(ember);
        }
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.LANTERN_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.LANTERN_BREAK;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("ChargeTicks", getChargeTicks());
        if (bossUuid != null) tag.putUUID("Boss", bossUuid);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(DATA_CHARGE_TICKS, tag.getInt("ChargeTicks"));
        if (tag.hasUUID("Boss")) bossUuid = tag.getUUID("Boss");
    }
}
