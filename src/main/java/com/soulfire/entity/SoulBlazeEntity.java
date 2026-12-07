package com.soulfire.entity;

import com.soulfire.network.SoulBurstVfxPayload;
import com.soulfire.registry.ModDamageTypes;
import com.soulfire.soul.SoulBurnHelper;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;

/**
 * Soul Blaze (灵魂烈焰人) — SM-4 AI State Machine:
 * 0=HOVER_IDLE, 1=SHIELDED_COMBAT, 2=VOLLEY_CAST, 3=SOUL_DRAIN, 4=SHIELD_BROKEN.
 */
public class SoulBlazeEntity extends Monster {
    public static final int STATE_IDLE = 0;
    public static final int STATE_SHIELDED_COMBAT = 1;
    public static final int STATE_VOLLEY_CAST = 2;
    public static final int STATE_SOUL_DRAIN = 3;
    public static final int STATE_SHIELD_BROKEN = 4;

    private static final EntityDataAccessor<Integer> DATA_AI_STATE =
            SynchedEntityData.defineId(SoulBlazeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_SHIELD_ACTIVE =
            SynchedEntityData.defineId(SoulBlazeEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_DRAIN_TARGET_ID =
            SynchedEntityData.defineId(SoulBlazeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_BOSS_MINION =
            SynchedEntityData.defineId(SoulBlazeEntity.class, EntityDataSerializers.BOOLEAN);

    private int shieldRecoverTicks = 0;
    private int stunTicks = 0;
    private int drainCooldown = 100;
    private float allowedHeightOffset = 0.5F;
    private int nextHeightOffsetChangeTick = 0;

    public SoulBlazeEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 16;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 44.0)
                .add(Attributes.ATTACK_DAMAGE, 7.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 36.0)
                .add(Attributes.ARMOR, 4.0);
    }

    public static boolean checkSoulBlazeSpawnRules(EntityType<SoulBlazeEntity> type, ServerLevelAccessor level,
                                                   MobSpawnType spawnType, BlockPos pos, RandomSource random) {
        return level.getDifficulty() != Difficulty.PEACEFUL
                && SoulBurnHelper.isValidTowerGuardSpawn(level, spawnType, pos);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_AI_STATE, STATE_SHIELDED_COMBAT);
        builder.define(DATA_SHIELD_ACTIVE, true);
        builder.define(DATA_DRAIN_TARGET_ID, -1);
        builder.define(DATA_BOSS_MINION, false);
    }

    public int getAiState() { return this.entityData.get(DATA_AI_STATE); }
    public void setAiState(int state) { this.entityData.set(DATA_AI_STATE, state); }

    public boolean isShieldActive() { return this.entityData.get(DATA_SHIELD_ACTIVE); }
    public void setShieldActive(boolean active) { this.entityData.set(DATA_SHIELD_ACTIVE, active); }

    public int getDrainTargetId() { return this.entityData.get(DATA_DRAIN_TARGET_ID); }
    public void setDrainTargetId(int id) { this.entityData.set(DATA_DRAIN_TARGET_ID, id); }

    public boolean isBossMinion() { return this.entityData.get(DATA_BOSS_MINION); }
    public void setBossMinion(boolean minion) { this.entityData.set(DATA_BOSS_MINION, minion); }

    /** Configures this Soul Blaze as a Soul Sovereign Phase-2 escort minion: 24 HP, zero item/XP drops, high Soul Embers. */
    public void configureAsBossMinion() {
        setBossMinion(true);
        var maxHpAttr = this.getAttribute(Attributes.MAX_HEALTH);
        if (maxHpAttr != null) {
            maxHpAttr.setBaseValue(24.0);
        }
        this.setHealth(24.0F);
        for (net.minecraft.world.entity.EquipmentSlot slot : net.minecraft.world.entity.EquipmentSlot.values()) {
            this.setDropChance(slot, 0.0F);
        }
        this.xpReward = 0;
        this.setCanPickUpLoot(false);
        this.setPersistenceRequired();
    }

    @Override
    public boolean shouldDropLoot() {
        return !isBossMinion() && super.shouldDropLoot();
    }

    @Override
    public boolean shouldDropExperience() {
        return !isBossMinion() && super.shouldDropExperience();
    }

    @Override
    public boolean isAlliedTo(Entity entity) {
        if (isBossMinion()) {
            if (entity instanceof SoulSovereignEntity
                    || entity instanceof DarkSoulCoreEntity
                    || entity instanceof SovereignLanternEntity) {
                return true;
            }
            if (entity instanceof CinderedSkeletonEntity sk && sk.isBossMinion()) return true;
            if (entity instanceof SoulBlazeEntity bl && bl.isBossMinion()) return true;
        }
        return super.isAlliedTo(entity);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(3, new SoulBlazeCombatGoal(this));
        this.goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 1.0));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0, 0.0F));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 10.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public void onSoulIgnited() {
        if (isShieldActive()) {
            shatterShield(false);
        } else if (getAiState() == STATE_SOUL_DRAIN) {
            interruptDrain();
        }
    }

    public void onDeflectedFireballHit(@Nullable Entity attacker) {
        shatterShield(true);
        if (getAiState() == STATE_SOUL_DRAIN) {
            interruptDrain();
        }
    }

    public void shatterShield(boolean staggered) {
        if (level().isClientSide) return;
        setShieldActive(false);
        setAiState(STATE_SHIELD_BROKEN);
        shieldRecoverTicks = 160;
        if (staggered) {
            stunTicks = Math.max(stunTicks, 30);
        }
        level().playSound(null, blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.2F, 1.25F);
        level().playSound(null, blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE, 1.2F, 1.0F);
        if (level() instanceof ServerLevel sl) {
            PacketDistributor.sendToPlayersNear(sl, null, getX(), getY() + 1.0, getZ(), 48.0,
                    new SoulBurstVfxPayload(getX(), getY() + 1.0, getZ(), 2.4F, SoulBurstVfxPayload.STYLE_SHATTER, List.of()));
        }
    }

    private void interruptDrain() {
        setDrainTargetId(-1);
        shatterShield(true);
        drainCooldown = 180;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide) return super.hurt(source, amount);
        if (isBossMinion()
                && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)
                && source.getEntity() != null
                && this.isAlliedTo(source.getEntity())) {
            return false;
        }

        boolean isSoulDmg = ModDamageTypes.isSoulDamage(source)
                || (source.getDirectEntity() instanceof SoulFireballEntity fb && fb.isDeflected());

        if (getAiState() == STATE_SOUL_DRAIN && (isSoulDmg || amount >= 6.0F)) {
            interruptDrain();
        }

        if (isSoulDmg && isShieldActive()) {
            shatterShield(false);
        }

        if (isShieldActive() && !isSoulDmg && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            // 60% damage reduction while cyan soul shield holds!
            float reduced = amount * 0.40F;
            if (level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 1.1, getZ(), 8, 0.4, 0.5, 0.4, 0.04);
                sl.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.HOSTILE, 0.85F, 1.5F);
            }
            return super.hurt(source, reduced);
        }

        return super.hurt(source, amount);
    }

    @Override
    public void aiStep() {
        if (!this.onGround() && this.getDeltaMovement().y < 0.0) {
            this.setDeltaMovement(this.getDeltaMovement().multiply(1.0, 0.6, 1.0));
        }

        if (this.level().isClientSide) {
            if (this.random.nextInt(3) == 0) {
                this.level().addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                        this.getRandomX(0.5), this.getRandomY(), this.getRandomZ(0.5), 0.0, 0.02, 0.0);
            }
            if (isShieldActive() && this.tickCount % 4 == 0) {
                double ang = this.tickCount * 0.35;
                this.level().addParticle(ParticleTypes.SOUL,
                        getX() + Math.cos(ang) * 0.9, getY() + 1.0, getZ() + Math.sin(ang) * 0.9,
                        0, 0.01, 0);
            }
            if (isBossMinion() && this.tickCount % 5 == 0) {
                this.level().addParticle(ParticleTypes.WITCH,
                        this.getRandomX(0.5), this.getRandomY(), this.getRandomZ(0.5), 0.0, 0.02, 0.0);
            }
        } else {
            if (isBossMinion() && this.tickCount % 40 == 0 && this.level() instanceof ServerLevel sl) {
                if (sl.getEntitiesOfClass(SoulSovereignEntity.class, getBoundingBox().inflate(64.0), SoulSovereignEntity::isAlive).isEmpty()) {
                    sl.sendParticles(ParticleTypes.SOUL, getX(), getY() + 1.0, getZ(), 10, 0.35, 0.45, 0.35, 0.03);
                    discard();
                    return;
                }
            }
            if (stunTicks > 0) stunTicks--;
            if (drainCooldown > 0) drainCooldown--;
            if (!isShieldActive()) {
                if (shieldRecoverTicks > 0) {
                    shieldRecoverTicks--;
                    if (shieldRecoverTicks == 0) {
                        setShieldActive(true);
                        if (getAiState() == STATE_SHIELD_BROKEN) {
                            setAiState(STATE_SHIELDED_COMBAT);
                        }
                        level().playSound(null, blockPosition(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.HOSTILE, 0.9F, 1.4F);
                    }
                }
            }
        }

        super.aiStep();
    }

    @Override
    protected void customServerAiStep() {
        --this.nextHeightOffsetChangeTick;
        if (this.nextHeightOffsetChangeTick <= 0) {
            this.nextHeightOffsetChangeTick = 80;
            this.allowedHeightOffset = (float) this.random.triangle(0.8, 2.2);
        }

        LivingEntity target = this.getTarget();
        if (target != null && target.getEyeY() > this.getEyeY() + this.allowedHeightOffset && this.canAttack(target)) {
            Vec3 vel = this.getDeltaMovement();
            this.setDeltaMovement(this.getDeltaMovement().add(0.0, (0.3 - vel.y) * 0.3, 0.0));
            this.hasImpulse = true;
        }
        super.customServerAiStep();
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() { return SoundEvents.BLAZE_AMBIENT; }
    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.BLAZE_HURT; }
    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.BLAZE_DEATH; }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("ShieldActive", isShieldActive());
        tag.putInt("ShieldRecover", shieldRecoverTicks);
        tag.putInt("DrainCd", drainCooldown);
        if (isBossMinion()) {
            tag.putBoolean("BossMinion", true);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("ShieldActive")) setShieldActive(tag.getBoolean("ShieldActive"));
        shieldRecoverTicks = tag.getInt("ShieldRecover");
        drainCooldown = tag.getInt("DrainCd");
        setBossMinion(tag.getBoolean("BossMinion"));
        if (isBossMinion()) {
            this.xpReward = 0;
        }
    }

    /**
     * Integrated FSM combat goal handling VOLLEY_CAST and interruptible SOUL_DRAIN.
     */
    private static class SoulBlazeCombatGoal extends Goal {
        private final SoulBlazeEntity blaze;
        private int attackStep = 0;
        private int attackTime = 0;
        private int drainChannelTicks = 0;
        @Nullable
        private LivingEntity drainVictim = null;

        SoulBlazeCombatGoal(SoulBlazeEntity blaze) {
            this.blaze = blaze;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = blaze.getTarget();
            return target != null && target.isAlive() && blaze.canAttack(target);
        }

        @Override
        public void start() {
            attackStep = 0;
            attackTime = 15;
            drainChannelTicks = 0;
            drainVictim = null;
        }

        @Override
        public void stop() {
            blaze.setDrainTargetId(-1);
            drainVictim = null;
            drainChannelTicks = 0;
            blaze.setAiState(blaze.isShieldActive() ? STATE_SHIELDED_COMBAT : STATE_SHIELD_BROKEN);
        }

        @Override
        public void tick() {
            if (blaze.stunTicks > 0) return;

            LivingEntity target = blaze.getTarget();
            if (target == null) return;

            // Active SOUL_DRAIN channel
            if (drainChannelTicks > 0) {
                if (drainVictim == null || !drainVictim.isAlive() || blaze.distanceToSqr(drainVictim) > 196.0) {
                    finishDrain(false);
                    return;
                }
                blaze.getLookControl().setLookAt(drainVictim, 15.0F, 15.0F);
                drainChannelTicks--;
                if (drainChannelTicks % 15 == 0 && blaze.level() instanceof ServerLevel sl) {
                    blaze.heal(2.0F);
                    drainVictim.hurt(ModDamageTypes.soulBurn(sl, blaze, blaze), 2.0F);
                    sl.sendParticles(ParticleTypes.SOUL, blaze.getX(), blaze.getY() + 1.1, blaze.getZ(),
                            6, 0.3, 0.3, 0.3, 0.03);
                }
                if (drainChannelTicks == 0) {
                    finishDrain(true);
                }
                return;
            }

            // Check transition into SOUL_DRAIN when HP < 50%
            if (blaze.getHealth() < blaze.getMaxHealth() * 0.5F && blaze.drainCooldown == 0) {
                LivingEntity undead = findNearbyUndead();
                if (undead != null) {
                    drainVictim = undead;
                    drainChannelTicks = 60;
                    blaze.setDrainTargetId(undead.getId());
                    blaze.setAiState(STATE_SOUL_DRAIN);
                    blaze.level().playSound(null, blaze.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE, 1.1F, 0.85F);
                    return;
                }
            }

            double distSq = blaze.distanceToSqr(target);
            boolean hasSight = blaze.getSensing().hasLineOfSight(target);
            blaze.getLookControl().setLookAt(target, 12.0F, 12.0F);

            if (attackTime > 0) attackTime--;

            if (hasSight && distSq < 576.0) {
                if (attackTime <= 0) {
                    attackStep++;
                    if (attackStep == 1) {
                        // Charge windup
                        attackTime = 20;
                        blaze.setAiState(STATE_VOLLEY_CAST);
                    } else if (attackStep <= 4) {
                        // Fire 3-shot Soul Fireball volley spaced 6 ticks apart
                        attackTime = 6;
                        fireSoulFireball(target);
                    } else {
                        attackStep = 0;
                        attackTime = 55;
                        blaze.setAiState(blaze.isShieldActive() ? STATE_SHIELDED_COMBAT : STATE_SHIELD_BROKEN);
                    }
                }
            } else {
                blaze.getMoveControl().setWantedPosition(target.getX(), target.getY() + 1.5, target.getZ(), 1.0);
            }
        }

        private void finishDrain(boolean completed) {
            blaze.setDrainTargetId(-1);
            drainVictim = null;
            drainChannelTicks = 0;
            blaze.drainCooldown = completed ? 220 : 120;
            blaze.setAiState(blaze.isShieldActive() ? STATE_SHIELDED_COMBAT : STATE_SHIELD_BROKEN);
        }

        @Nullable
        private LivingEntity findNearbyUndead() {
            if (blaze.isBossMinion()) return null;
            AABB box = blaze.getBoundingBox().inflate(12.0);
            List<LivingEntity> candidates = blaze.level().getEntitiesOfClass(LivingEntity.class, box,
                    e -> e != blaze && e.isAlive() && !blaze.isAlliedTo(e) && e.getType().is(EntityTypeTags.UNDEAD));
            return candidates.isEmpty() ? null : candidates.get(0);
        }

        private void fireSoulFireball(LivingEntity target) {
            Vec3 origin = new Vec3(blaze.getX(), blaze.getY(0.55), blaze.getZ());
            Vec3 aim = new Vec3(
                    target.getX() - origin.x,
                    target.getY(0.5) - origin.y,
                    target.getZ() - origin.z
            );
            SoulFireballEntity fireball = new SoulFireballEntity(blaze.level(), blaze, aim);
            fireball.setPos(origin.x, origin.y, origin.z);
            blaze.level().addFreshEntity(fireball);
            blaze.level().playSound(null, blaze.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1.0F, 1.25F);
        }
    }
}
