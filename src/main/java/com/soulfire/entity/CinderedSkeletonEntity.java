package com.soulfire.entity;

import com.soulfire.network.SoulBurstVfxPayload;
import com.soulfire.registry.ModDamageTypes;
import com.soulfire.registry.ModItems;
import com.soulfire.registry.ModMobEffects;
import com.soulfire.soul.SoulBurnHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.alchemy.PotionContents;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.Nullable;

/**
 * Cindered Skeleton (不灭枯骨) — SM-5 Life / Ash-Pile / Revive / Purify State Machine.
 * - Wields a Soul Flame bow (applies brief Soul Burn).
 * - If reduced to 0 HP WITHOUT Soul Burn, collapses into a trembling ASH_PILE for 100 ticks
 *   and revives at 60% HP unless purified by Soul Fire / Soul Burn during that window!
 */
public class CinderedSkeletonEntity extends Skeleton {
    public static final int PHASE_ALIVE = 0;
    public static final int PHASE_ASH_PILE = 1;
    public static final int PHASE_REVIVING = 2;

    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(CinderedSkeletonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ASH_TICKS =
            SynchedEntityData.defineId(CinderedSkeletonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_BOSS_MINION =
            SynchedEntityData.defineId(CinderedSkeletonEntity.class, EntityDataSerializers.BOOLEAN);

    private static final EntityDimensions ASH_DIMENSIONS = EntityDimensions.scalable(0.85F, 0.45F);

    private boolean purifiedDeath = false;

    public CinderedSkeletonEntity(EntityType<? extends Skeleton> type, Level level) {
        super(type, level);
        this.xpReward = 10;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Skeleton.createAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.MOVEMENT_SPEED, 0.26)
                .add(Attributes.ARMOR, 2.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, PHASE_ALIVE);
        builder.define(DATA_ASH_TICKS, 0);
        builder.define(DATA_BOSS_MINION, false);
    }

    public int getPhase() { return this.entityData.get(DATA_PHASE); }
    public void setPhase(int phase) {
        this.entityData.set(DATA_PHASE, phase);
        this.refreshDimensions();
    }

    public int getAshTicks() { return this.entityData.get(DATA_ASH_TICKS); }
    public void setAshTicks(int ticks) { this.entityData.set(DATA_ASH_TICKS, Math.max(0, ticks)); }

    public boolean isBossMinion() { return this.entityData.get(DATA_BOSS_MINION); }
    public void setBossMinion(boolean minion) { this.entityData.set(DATA_BOSS_MINION, minion); }

    public boolean wasPurifiedDeath() { return this.purifiedDeath; }

    /** Configures this skeleton as a Soul Sovereign summoned minion: 14 HP, zero item/XP drops, generous Soul Embers. */
    public void configureAsBossMinion() {
        setBossMinion(true);
        var maxHpAttr = this.getAttribute(Attributes.MAX_HEALTH);
        if (maxHpAttr != null) {
            maxHpAttr.setBaseValue(14.0);
        }
        this.setHealth(14.0F);
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        for (EquipmentSlot slot : EquipmentSlot.values()) {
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

    public boolean isAshPile() { return getPhase() == PHASE_ASH_PILE; }
    public boolean isAlivePhase() { return getPhase() == PHASE_ALIVE; }

    @Override
    public EntityDimensions getDefaultDimensions(Pose pose) {
        return isAshPile() ? ASH_DIMENSIONS : super.getDefaultDimensions(pose);
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        MobSpawnType spawnType, @Nullable SpawnGroupData groupData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, spawnType, groupData);
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        return data;
    }

    @Override
    protected AbstractArrow getArrow(ItemStack arrowStack, float velocity, @Nullable ItemStack weapon) {
        AbstractArrow arrow = super.getArrow(arrowStack, velocity, weapon);
        SoulBurnHelper.markSoulArrow(arrow);
        return arrow;
    }

    @Override
    public boolean isPushable() {
        return isAlivePhase() && super.isPushable();
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        super.setTarget(isAlivePhase() ? target : null);
    }

    @Override
    public void performRangedAttack(LivingEntity target, float velocity) {
        if (!isAlivePhase()) return;
        super.performRangedAttack(target, velocity);
    }

    @Override
    public boolean doHurtTarget(Entity entity) {
        if (!isAlivePhase()) return false;
        return super.doHurtTarget(entity);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide) return super.hurt(source, amount);

        // Creative /kill or void always kills cleanly
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            purifiedDeath = true;
            return super.hurt(source, amount);
        }
        if (isBossMinion() && source.getEntity() != null && this.isAlliedTo(source.getEntity())) {
            return false;
        }

        boolean soulAttack = isSoulPurifyingSource(source);

        // ASH_PILE state: immune to mundane hits; ANY soul fire source purifies immediately!
        if (isAshPile()) {
            if (soulAttack) {
                purifyFromAsh(source.getEntity());
                return true;
            }
            if (level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.ASH, getX(), getY() + 0.25, getZ(), 10, 0.35, 0.15, 0.35, 0.02);
                sl.playSound(null, blockPosition(), SoundEvents.SKELETON_STEP, SoundSource.HOSTILE, 0.8F, 0.65F);
            }
            return false;
        }

        // REVIVING state: soul attack immediately purifies too
        if (getPhase() == PHASE_REVIVING && soulAttack) {
            purifyFromAsh(source.getEntity());
            return true;
        }

        // ALIVE state: check if this hit is lethal
        boolean alreadySoulBurning = SoulBurnHelper.hasSoulBurn(this)
                || SoulBurnHelper.isOnSoulFire(this)
                || level().getBlockState(blockPosition()).is(Blocks.SOUL_FIRE);
        if (soulAttack || alreadySoulBurning) {
            purifiedDeath = true;
        }

        return super.hurt(source, amount);
    }

    @Override
    public void die(DamageSource damageSource) {
        if (!level().isClientSide
                && !purifiedDeath
                && !damageSource.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && !isSoulPurifyingSource(damageSource)
                && !SoulBurnHelper.hasSoulBurn(this)
                && !SoulBurnHelper.isOnSoulFire(this)) {
            // Unpurified lethal damage -> collapse into ASH_PILE instead of dying!
            this.setHealth(1.0F);
            this.setPhase(PHASE_ASH_PILE);
            this.setAshTicks(100);
            this.setDeltaMovement(0, 0, 0);
            this.setTarget(null);
            if (level() instanceof ServerLevel sl) {
                sl.playSound(null, blockPosition(), SoundEvents.SKELETON_DEATH, SoundSource.HOSTILE, 0.9F, 0.7F);
                sl.sendParticles(ParticleTypes.ASH, getX(), getY() + 0.3, getZ(), 24, 0.4, 0.2, 0.4, 0.03);
            }
            return;
        }
        super.die(damageSource);
    }

    /**
     * Permanently purifies an ASH_PILE Cindered Skeleton with cyan star burst + bonus crystal chance!
     */
    public void purifyFromAsh(@Nullable Entity purifier) {
        if (!(level() instanceof ServerLevel sl) || !this.isAlive()) return;
        this.purifiedDeath = true;
        this.setPhase(PHASE_ALIVE);

        sl.playSound(null, blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE, 1.2F, 1.35F);
        sl.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 0.9F, 1.4F);
        PacketDistributor.sendToPlayersNear(sl, null, getX(), getY() + 0.45, getZ(), 48.0,
                new SoulBurstVfxPayload(getX(), getY() + 0.45, getZ(), 2.2F, SoulBurstVfxPayload.STYLE_SHATTER, List.of()));

        // Bonus purification reward (skipped for Boss summoned minions — they drop Soul Embers only, zero items!)
        if (!isBossMinion()) {
            if (sl.random.nextFloat() < 0.12F) {
                this.spawnAtLocation(ModItems.CRYING_SOUL_CRYSTAL.get());
            }
            this.spawnAtLocation(ModItems.SOUL_EMBER_DUST.get());
        }

        if (purifier instanceof net.minecraft.world.entity.player.Player player) {
            this.setLastHurtByPlayer(player);
        }
        DamageSource src = ModDamageTypes.soulBurn(sl, purifier, purifier);
        this.setHealth(0.0F);
        super.die(src);
    }

    @Override
    public void tick() {
        super.tick();
        if (isBossMinion()) {
            if (level().isClientSide) {
                if (this.tickCount % 5 == 0) {
                    level().addParticle(ParticleTypes.WITCH,
                            getX() + (random.nextDouble() - 0.5) * 0.5,
                            getY() + 0.9 + random.nextDouble() * 0.6,
                            getZ() + (random.nextDouble() - 0.5) * 0.5,
                            0.0, 0.02, 0.0);
                }
            } else if (this.tickCount % 40 == 0 && level() instanceof ServerLevel sl) {
                if (sl.getEntitiesOfClass(SoulSovereignEntity.class, getBoundingBox().inflate(64.0), SoulSovereignEntity::isAlive).isEmpty()) {
                    sl.sendParticles(ParticleTypes.SOUL, getX(), getY() + 0.9, getZ(), 8, 0.3, 0.4, 0.3, 0.03);
                    discard();
                    return;
                }
            }
        }
        int phase = getPhase();

        if (phase == PHASE_ASH_PILE) {
            this.getNavigation().stop();
            this.setTarget(null);
            this.setDeltaMovement(0, Math.min(0, this.getDeltaMovement().y), 0);
            if (level().isClientSide) {
                if (this.tickCount % 3 == 0) {
                    level().addParticle(ParticleTypes.ASH,
                            getX() + (random.nextDouble() - 0.5) * 0.6,
                            getY() + 0.2,
                            getZ() + (random.nextDouble() - 0.5) * 0.6,
                            0, 0.02, 0);
                }
                if (this.tickCount % 8 == 0) {
                    level().addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                            getX() + (random.nextDouble() - 0.5) * 0.4,
                            getY() + 0.15,
                            getZ() + (random.nextDouble() - 0.5) * 0.4,
                            0, 0.02, 0);
                }
            } else {
                // Standing inside Soul Fire or afflicted by Soul Burn/Soul Fire immediately purifies the ash pile!
                if (level().getBlockState(blockPosition()).is(Blocks.SOUL_FIRE)
                        || SoulBurnHelper.hasSoulBurn(this)
                        || SoulBurnHelper.isOnSoulFire(this)) {
                    purifyFromAsh(null);
                    return;
                }
                int rem = getAshTicks() - 1;
                setAshTicks(rem);
                if (rem <= 0) {
                    setPhase(PHASE_REVIVING);
                    setAshTicks(20);
                    level().playSound(null, blockPosition(), SoundEvents.SKELETON_AMBIENT, SoundSource.HOSTILE, 1.0F, 0.8F);
                }
            }
        } else if (phase == PHASE_REVIVING && !level().isClientSide) {
            int rem = getAshTicks() - 1;
            setAshTicks(rem);
            if (level() instanceof ServerLevel sl && rem % 4 == 0) {
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 0.5, getZ(), 6, 0.3, 0.5, 0.3, 0.03);
            }
            if (rem <= 0) {
                setPhase(PHASE_ALIVE);
                this.purifiedDeath = false;
                this.setHealth(this.getMaxHealth() * 0.60F);
                if (level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.ASH, getX(), getY() + 1.0, getZ(), 20, 0.4, 0.6, 0.4, 0.05);
                }
            }
        }
    }

    private boolean isSoulPurifyingSource(DamageSource source) {
        if (ModDamageTypes.isSoulDamage(source)) return true;
        if (source.getDirectEntity() instanceof SoulFireballEntity) return true;
        if (source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.ThrownTrident trident) {
            if (com.soulfire.registry.ModEnchantments.getLevel(level(), trident.getWeaponItem(),
                    com.soulfire.registry.ModEnchantments.SOUL_ASPECT) > 0) {
                return true;
            }
        }
        if (source.getDirectEntity() instanceof AbstractArrow arrow && SoulBurnHelper.isSoulArrow(arrow)) return true;
        if (source.getDirectEntity() instanceof Arrow tipped) {
            PotionContents contents = tipped.getPickupItemStackOrigin()
                    .getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
            for (MobEffectInstance eff : contents.getAllEffects()) {
                if (eff.is(ModMobEffects.SOUL_BURN)) return true;
            }
        }
        if (source.getDirectEntity() instanceof LivingEntity attacker) {
            if (com.soulfire.registry.ModEnchantments.getLevel(level(), attacker.getMainHandItem(),
                    com.soulfire.registry.ModEnchantments.SOUL_ASPECT) > 0) {
                return true;
            }
        }
        return false;
    }

    public static boolean checkCinderedSkeletonSpawnRules(EntityType<CinderedSkeletonEntity> type,
                                                          ServerLevelAccessor level, MobSpawnType spawnType,
                                                          BlockPos pos, RandomSource random) {
        return Monster.checkAnyLightMonsterSpawnRules(type, level, spawnType, pos, random)
                && SoulBurnHelper.isValidTowerGuardSpawn(level, spawnType, pos);
    }

    @Override
    protected boolean isSunBurnTick() {
        // Cindered Skeletons are forged in Nether cold flame; they do not burn in daylight!
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Phase", getPhase());
        tag.putInt("AshTicks", getAshTicks());
        if (isBossMinion()) {
            tag.putBoolean("BossMinion", true);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setPhase(tag.getInt("Phase"));
        setAshTicks(tag.getInt("AshTicks"));
        setBossMinion(tag.getBoolean("BossMinion"));
        if (isBossMinion()) {
            this.xpReward = 0;
        }
    }
}
