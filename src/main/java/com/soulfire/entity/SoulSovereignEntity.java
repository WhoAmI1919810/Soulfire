package com.soulfire.entity;

import com.soulfire.SoulfireMod;
import com.soulfire.network.SoulBurstVfxPayload;
import com.soulfire.registry.ModBlocks;
import com.soulfire.registry.ModDamageTypes;
import com.soulfire.registry.ModEntities;
import com.soulfire.soul.SoulBurnHelper;
import com.soulfire.soul.SoulSovereignSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The Soul Sovereign (泣魂执火者) — Soulfire's flagship mirror Boss.
 * - 240 HP, Armor 4, non-destructive across all skills (0 blocks broken).
 * - True floating travel physics with pillar/dais obstacle avoidance (never freezes in place).
 * - Soul Carapace: 65% DR vs non-Soul-Burst damage; Soul Burst penetrates 100% and builds cumulative brittleness (3).
 *   Single p>=3 Soul Burst, Lantern Nova, or Soul TNT on burning Boss shatters immediately into 6.5s Exposed stagger (1.35x all damage).
 * - Combat-driven Soul Ember shedding on Carapace shatter, deflected fireballs, cast interrupts, Phase 2 transition,
 *   and Exposed damage milestones so Soul Lantern recharging flows smoothly from Phase 1 onward.
 * - On death, manifests a reward Chest on the arena floor (richest First Clear loot table, slightly leaner Repeat Clear loot table).
 */
public class SoulSovereignEntity extends Monster {
    public static final int BRITTLENESS_THRESHOLD = 3;
    public static final int EXPOSED_DURATION_TICKS = 130; // 6.5 seconds

    public static final int ACTION_IDLE = 0;
    public static final int ACTION_SWEEP = 1;
    public static final int ACTION_VOLLEY = 2;
    public static final int ACTION_MIRROR_CAST = 3;
    public static final int ACTION_SOUL_STEP = 4;
    public static final int ACTION_SIGILS = 5;
    public static final int ACTION_SUMMON = 6;
    public static final int ACTION_LANTERN = 7;
    public static final int ACTION_EXPOSED = 8;
    public static final int ACTION_MINION_SUMMON = 9;

    private static final ResourceKey<LootTable> FIRST_KILL_CHEST_LOOT = ResourceKey.create(
            Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "chests/soul_sovereign_first_kill")
    );
    private static final ResourceKey<LootTable> REPEAT_KILL_CHEST_LOOT = ResourceKey.create(
            Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "chests/soul_sovereign_repeat_kill")
    );

    private static final EntityDataAccessor<Boolean> DATA_CARAPACE =
            SynchedEntityData.defineId(SoulSovereignEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_BRITTLENESS =
            SynchedEntityData.defineId(SoulSovereignEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_EXPOSED_TICKS =
            SynchedEntityData.defineId(SoulSovereignEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_PHASE2 =
            SynchedEntityData.defineId(SoulSovereignEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_ACTION =
            SynchedEntityData.defineId(SoulSovereignEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION_TICKS =
            SynchedEntityData.defineId(SoulSovereignEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_MIRROR_TARGET_ID =
            SynchedEntityData.defineId(SoulSovereignEntity.class, EntityDataSerializers.INT);

    private final ServerBossEvent bossEvent = new ServerBossEvent(
            this.getDisplayName(),
            BossEvent.BossBarColor.PURPLE,
            BossEvent.BossBarOverlay.NOTCHED_6
    );

    @Nullable
    private BlockPos arenaCenter;
    private int actionTimer = 0;
    private int actionDuration = 0;
    private int globalCooldown = 18;
    private int sweepCooldown = 28;
    private int volleyCooldown = 36;
    private int mirrorCooldown = 70;
    private int stepCooldown = 120;
    private int sigilCooldown = 75;
    private int coreSummonCooldown = 90;
    private int minionSummonCooldown = 85;
    private int lanternCooldown = 170;
    private int flinchTicks = 0;
    private int strafeDir = 1;
    private int strafeFlipTimer = 55;
    private int stuckTicks = 0;
    private int noLosTicks = 0;
    private float idleOrbitAngle = 0.0F;
    private float exposedDamageEmberAccum = 0.0F;
    private double lastMoveCheckX = 0.0;
    private double lastMoveCheckZ = 0.0;
    private int volleyFired = 0;
    private boolean rewardChestPlaced = false;
    @Nullable
    private Vec3 pendingStepTarget;
    private final List<Vec3> pendingSigils = new ArrayList<>();
    private float clientExposedPrev = 0.0F;
    private float clientExposedCurr = 0.0F;

    public SoulSovereignEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
        this.xpReward = 120;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 240.0)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.ATTACK_DAMAGE, 8.0)
                .add(Attributes.MOVEMENT_SPEED, 0.30)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.85)
                .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_CARAPACE, true);
        builder.define(DATA_BRITTLENESS, 0);
        builder.define(DATA_EXPOSED_TICKS, 0);
        builder.define(DATA_PHASE2, false);
        builder.define(DATA_ACTION, ACTION_IDLE);
        builder.define(DATA_ACTION_TICKS, 0);
        builder.define(DATA_MIRROR_TARGET_ID, -1);
    }

    public boolean isCarapaceIntact() { return this.entityData.get(DATA_CARAPACE); }
    public int getBrittleness() { return this.entityData.get(DATA_BRITTLENESS); }
    public int getExposedTicks() { return this.entityData.get(DATA_EXPOSED_TICKS); }
    public boolean isExposed() { return getExposedTicks() > 0; }
    public boolean isPhase2() { return this.entityData.get(DATA_PHASE2); }
    public int getAction() { return this.entityData.get(DATA_ACTION); }
    public int getActionTicks() { return this.entityData.get(DATA_ACTION_TICKS); }
    public int getMirrorTargetId() { return this.entityData.get(DATA_MIRROR_TARGET_ID); }

    public float getExposedBlend(float partialTick) {
        return Mth.lerp(partialTick, clientExposedPrev, clientExposedCurr);
    }

    public void setArenaCenter(BlockPos pos) {
        this.arenaCenter = pos.immutable();
    }

    @Nullable
    public BlockPos getArenaCenter() {
        return arenaCenter;
    }

    public boolean canRepairBrittleness() {
        return isCarapaceIntact() && !isExposed() && getBrittleness() > 0;
    }

    public void repairBrittleness(int amount) {
        if (!canRepairBrittleness()) return;
        this.entityData.set(DATA_BRITTLENESS, Math.max(0, getBrittleness() - amount));
    }

    @Override
    public boolean isAlliedTo(Entity entity) {
        if (entity instanceof DarkSoulCoreEntity || entity instanceof SovereignLanternEntity) {
            return true;
        }
        if (entity instanceof CinderedSkeletonEntity sk && sk.isBossMinion()) return true;
        if (entity instanceof SoulBlazeEntity bl && bl.isBossMinion()) return true;
        return super.isAlliedTo(entity);
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public void travel(Vec3 travelVector) {
        // Pure hovering/floating movement: bypasses vanilla ground friction (0.546) that caused the Boss to stall!
        if (this.isControlledByLocalInstance() || !this.level().isClientSide) {
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.90, 0.88, 0.90));
        }
        this.calculateEntityAnimation(false);
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
    }

    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        this.bossEvent.setName(this.getDisplayName());
    }

    /**
     * Spawns Soul Ember orbs gently arced toward the player (so they smoothly enter lantern homing range!).
     */
    public void shedSoulEmbers(ServerLevel sl, int count, @Nullable Entity biasToward) {
        if (count <= 0) return;
        Vec3 biasDir = Vec3.ZERO;
        if (biasToward != null && biasToward.isAlive()) {
            Vec3 d = biasToward.position().subtract(this.position());
            if (d.horizontalDistanceSqr() > 1e-4) {
                biasDir = new Vec3(d.x, 0.0, d.z).normalize();
            }
        }
        for (int i = 0; i < count; i++) {
            double ang = (Math.PI * 2.0 * i) / count + sl.random.nextDouble() * 0.45;
            double ox = Math.cos(ang) * 0.65;
            double oz = Math.sin(ang) * 0.65;
            SoulEmberEntity ember = new SoulEmberEntity(sl,
                    getX() + ox, getY() + 1.35 + sl.random.nextDouble() * 0.45, getZ() + oz);
            ember.setDeltaMovement(
                    Math.cos(ang) * 0.14 + biasDir.x * 0.14,
                    0.16 + sl.random.nextDouble() * 0.10,
                    Math.sin(ang) * 0.14 + biasDir.z * 0.14
            );
            sl.addFreshEntity(ember);
        }
    }

    /**
     * Called when Soul Burst, Lantern Nova, Soul TNT (on burning Boss), or Dark Soul Core chain blast hits the Boss.
     * Interrupts Mirror Soul Burst cast immediately, builds cumulative brittleness toward 3, and sheds Soul Embers!
     */
    public void onSoulBurstHit(int soulBurnLevel, boolean instantBreak) {
        if (level().isClientSide || !this.isAlive() || !(level() instanceof ServerLevel sl)) return;
        LivingEntity biasTarget = this.getTarget();

        // Preemptive Soul Burst ALWAYS interrupts Mirror Soul Burst cast and rewards 4 Soul Embers!
        if (getAction() == ACTION_MIRROR_CAST) {
            cancelCurrentAction();
            flinchTicks = Math.max(flinchTicks, 22);
            shedSoulEmbers(sl, 4, biasTarget);
            sl.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE, 1.2F, 0.9F);
        }

        if (isExposed() || !isCarapaceIntact()) return;

        int next = getBrittleness() + Math.max(1, soulBurnLevel);
        if (instantBreak || soulBurnLevel >= BRITTLENESS_THRESHOLD || next >= BRITTLENESS_THRESHOLD) {
            enterExposedStagger(EXPOSED_DURATION_TICKS);
        } else {
            this.entityData.set(DATA_BRITTLENESS, next);
            shedSoulEmbers(sl, 2, biasTarget);
            sl.playSound(null, blockPosition(), SoundEvents.GLASS_HIT, SoundSource.HOSTILE, 1.1F, 1.2F + next * 0.15F);
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 1.55, getZ(),
                    16, 0.55, 0.6, 0.55, 0.08);
        }
    }

    /**
     * Called when a player deflects one of the Boss's slow Soul Fireballs straight back into the Boss:
     * applies +2 Soul Burn stacks, interrupts cast, staggers briefly, and sheds 4 Soul Embers!
     */
    public void onDeflectedFireballHit(@Nullable Entity attacker) {
        if (level().isClientSide || !this.isAlive() || !(level() instanceof ServerLevel sl)) return;
        SoulBurnHelper.applySoulBurnAndFire(this, 160, 2, true);
        if (getAction() == ACTION_MIRROR_CAST || getAction() == ACTION_VOLLEY) {
            cancelCurrentAction();
        }
        flinchTicks = Math.max(flinchTicks, 24);
        shedSoulEmbers(sl, 4, attacker != null ? attacker : this.getTarget());
        sl.playSound(null, blockPosition(), SoundEvents.SHIELD_BREAK, SoundSource.HOSTILE, 1.1F, 1.2F);
        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 1.6, getZ(), 20, 0.5, 0.6, 0.5, 0.09);
    }

    public void enterExposedStagger(int ticks) {
        cancelCurrentAction();
        this.entityData.set(DATA_CARAPACE, false);
        this.entityData.set(DATA_BRITTLENESS, 0);
        this.entityData.set(DATA_EXPOSED_TICKS, ticks);
        this.entityData.set(DATA_ACTION, ACTION_EXPOSED);
        this.entityData.set(DATA_ACTION_TICKS, 0);
        this.exposedDamageEmberAccum = 0.0F;
        this.bossEvent.setColor(BossEvent.BossBarColor.BLUE);

        if (level() instanceof ServerLevel sl) {
            // Shattering Soul Carapace bursts 6 Soul Embers outward toward the player!
            shedSoulEmbers(sl, 6, this.getTarget());
            sl.playSound(null, getX(), getY() + 1.6, getZ(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.6F, 0.95F);
            sl.playSound(null, getX(), getY() + 1.6, getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE, 1.8F, 0.85F);
            sl.playSound(null, getX(), getY() + 1.6, getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.3F, 1.35F);
            PacketDistributor.sendToPlayersNear(sl, null, getX(), getY() + 1.5, getZ(), 64.0,
                    new SoulBurstVfxPayload(getX(), getY() + 1.5, getZ(), 4.8F, SoulBurstVfxPayload.STYLE_SHATTER, List.of()));
        }
    }

    private void cancelCurrentAction() {
        this.entityData.set(DATA_ACTION, ACTION_IDLE);
        this.entityData.set(DATA_ACTION_TICKS, 0);
        this.entityData.set(DATA_MIRROR_TARGET_ID, -1);
        this.actionTimer = 0;
        this.actionDuration = 0;
        this.pendingStepTarget = null;
        this.pendingSigils.clear();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide) return super.hurt(source, amount);
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }
        if (source.getEntity() != null && isAlliedTo(source.getEntity())) {
            return false;
        }

        float modified = amount;
        boolean wasExposed = isExposed();
        if (wasExposed) {
            // 6.5s Exposed vulnerability: 1.35x ALL damage!
            modified = amount * 1.35F;
        } else if (isCarapaceIntact() && !source.is(ModDamageTypes.SOUL_BURST)) {
            // Soul Carapace: 65% DR against non-Soul-Burst damage; Soul Burst penetrates 100%!
            modified = amount * 0.35F;
            if (level() instanceof ServerLevel sl && amount >= 1.5F) {
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 1.6, getZ(), 6, 0.45, 0.55, 0.45, 0.04);
                sl.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.HOSTILE, 0.7F, 1.45F);
            }
        }

        float preHp = this.getHealth();
        boolean applied = super.hurt(source, modified);
        if (applied && wasExposed && level() instanceof ServerLevel sl) {
            float dealt = Math.max(0.0F, preHp - this.getHealth());
            exposedDamageEmberAccum += dealt;
            while (exposedDamageEmberAccum >= 16.0F) {
                exposedDamageEmberAccum -= 16.0F;
                shedSoulEmbers(sl, 2, source.getEntity());
            }
        }
        return applied;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            clientExposedPrev = clientExposedCurr;
            float target = isExposed() ? 1.0F : 0.0F;
            clientExposedCurr = Mth.lerp(0.18F, clientExposedCurr, target);
            spawnClientAmbientParticles();
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel sl)) return;

        if (arenaCenter == null) {
            arenaCenter = blockPosition();
        }

        // Boss bar live sync
        this.bossEvent.setProgress(Mth.clamp(this.getHealth() / this.getMaxHealth(), 0.0F, 1.0F));
        this.bossEvent.setColor(isExposed() ? BossEvent.BossBarColor.BLUE : BossEvent.BossBarColor.PURPLE);

        // Trigger Phase 2 at <= 50% HP
        if (!isPhase2() && this.getHealth() <= this.getMaxHealth() * 0.5F) {
            enterPhase2(sl);
        }

        // Tick down cooldowns
        if (globalCooldown > 0) globalCooldown--;
        if (sweepCooldown > 0) sweepCooldown--;
        if (volleyCooldown > 0) volleyCooldown--;
        if (mirrorCooldown > 0) mirrorCooldown--;
        if (stepCooldown > 0) stepCooldown--;
        if (sigilCooldown > 0) sigilCooldown--;
        if (coreSummonCooldown > 0) coreSummonCooldown--;
        if (minionSummonCooldown > 0) minionSummonCooldown--;
        if (lanternCooldown > 0) lanternCooldown--;
        if (flinchTicks > 0) flinchTicks--;

        // Handle Exposed Stagger window (6.5s)
        int exposedRem = getExposedTicks();
        if (exposedRem > 0) {
            exposedRem--;
            this.entityData.set(DATA_EXPOSED_TICKS, exposedRem);
            this.setDeltaMovement(this.getDeltaMovement().scale(0.80));
            if (exposedRem % 5 == 0) {
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 1.45, getZ(), 6, 0.35, 0.35, 0.35, 0.05);
            }
            if (exposedRem == 0) {
                reformSoulCarapace(sl);
            }
            return;
        }

        Player target = acquireTarget(sl);
        if (target == null) {
            cancelCurrentAction();
            patrolArenaIdle(sl);
            return;
        }
        this.setTarget(target);
        faceTarget(target);

        if (flinchTicks > 0) {
            this.setDeltaMovement(this.getDeltaMovement().scale(0.75));
            return;
        }

        // Track sightline loss so Boss proactively strafes around pillars or uses sigils/step
        if (hasLineOfSight(target)) {
            noLosTicks = 0;
        } else {
            noLosTicks++;
        }

        // Tick active skill state machine
        int action = getAction();
        if (action != ACTION_IDLE && action != ACTION_EXPOSED) {
            tickActiveAction(sl, target, action);
            return;
        }

        // Active, smooth floating hover & obstacle avoidance
        maintainCombatHover(sl, target, 1.0F);

        if (globalCooldown > 0) return;
        chooseNextAction(sl, target);
    }

    private void patrolArenaIdle(ServerLevel sl) {
        // Gentle solemn patrol circle around the altar when idle / observed by Creative players (never statue-frozen!)
        idleOrbitAngle += 0.025F;
        Vec3 center = Vec3.atCenterOf(arenaCenter);
        double gx = center.x + Math.cos(idleOrbitAngle) * 3.6;
        double gz = center.z + Math.sin(idleOrbitAngle) * 3.6;
        double floorY = findFloorY(sl, BlockPos.containing(gx, getY(), gz));
        double gy = floorY + 1.35 + Math.sin(tickCount * 0.08) * 0.25;

        Vec3 desired = new Vec3(gx - getX(), gy - getY(), gz - getZ());
        double len = desired.horizontalDistance();
        Vec3 horiz = len > 0.2 ? new Vec3(desired.x / len, 0, desired.z / len).scale(Math.min(0.11, len * 0.25)) : Vec3.ZERO;
        double vy = Mth.clamp(desired.y * 0.14, -0.12, 0.12);
        this.setDeltaMovement(this.getDeltaMovement().lerp(new Vec3(horiz.x, vy, horiz.z), 0.25));

        // Watch any nearby player (including Creative observers)
        Player observer = sl.getNearestPlayer(this, 24.0);
        if (observer != null) {
            faceTarget(observer);
        } else if (len > 0.2) {
            float yaw = (float) (Mth.atan2(horiz.z, horiz.x) * (180.0 / Math.PI)) - 90.0F;
            this.setYRot(Mth.rotLerp(0.12F, this.getYRot(), yaw));
            this.yBodyRot = this.getYRot();
            this.yHeadRot = this.getYRot();
        }
    }

    private void spawnClientAmbientParticles() {
        if (tickCount % 3 == 0) {
            level().addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                    getX() + (random.nextDouble() - 0.5) * 0.9,
                    getY() + 0.5 + random.nextDouble() * 1.9,
                    getZ() + (random.nextDouble() - 0.5) * 0.9,
                    0.0, 0.03, 0.0);
        }
        if (tickCount % 5 == 0) {
            level().addParticle(ParticleTypes.FALLING_OBSIDIAN_TEAR,
                    getX() + (random.nextDouble() - 0.5) * 0.8,
                    getY() + 2.3,
                    getZ() + (random.nextDouble() - 0.5) * 0.8,
                    0.0, -0.02, 0.0);
        }
        if (isExposed() && tickCount % 2 == 0) {
            level().addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                    getX() + (random.nextDouble() - 0.5) * 0.5,
                    getY() + 1.35,
                    getZ() + (random.nextDouble() - 0.5) * 0.5,
                    (random.nextDouble() - 0.5) * 0.08, 0.08, (random.nextDouble() - 0.5) * 0.08);
        }
        if (getAction() == ACTION_MIRROR_CAST) {
            Entity mirrorTarget = level().getEntity(getMirrorTargetId());
            if (mirrorTarget != null && mirrorTarget.isAlive()) {
                Vec3 from = mirrorTarget.position().add(0, mirrorTarget.getBbHeight() * 0.55, 0);
                Vec3 to = position().add(0, 1.65, 0);
                Vec3 vel = to.subtract(from).normalize().scale(0.28);
                level().addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                        from.x + (random.nextDouble() - 0.5) * 0.5,
                        from.y + (random.nextDouble() - 0.5) * 0.4,
                        from.z + (random.nextDouble() - 0.5) * 0.5,
                        vel.x, vel.y, vel.z);
            }
        }
    }

    private void enterPhase2(ServerLevel sl) {
        this.entityData.set(DATA_PHASE2, true);
        shedSoulEmbers(sl, 6, this.getTarget());
        sl.playSound(null, getX(), getY() + 1.5, getZ(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.2F, 1.05F);
        sl.playSound(null, getX(), getY() + 1.5, getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE, 1.8F, 0.78F);
        PacketDistributor.sendToPlayersNear(sl, null, getX(), getY() + 1.5, getZ(), 64.0,
                new SoulBurstVfxPayload(getX(), getY() + 1.5, getZ(), 8.0F, SoulBurstVfxPayload.STYLE_SUPER_BURST, List.of()));
        coreSummonCooldown = 25;
        lanternCooldown = 110;
        sigilCooldown = 45;
    }

    private void reformSoulCarapace(ServerLevel sl) {
        this.entityData.set(DATA_CARAPACE, true);
        this.entityData.set(DATA_BRITTLENESS, 0);
        this.entityData.set(DATA_ACTION, ACTION_IDLE);
        this.entityData.set(DATA_ACTION_TICKS, 0);
        this.bossEvent.setColor(BossEvent.BossBarColor.PURPLE);
        sl.playSound(null, getX(), getY() + 1.5, getZ(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.HOSTILE, 1.2F, 1.25F);
        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 1.5, getZ(), 24, 0.7, 0.8, 0.7, 0.06);

        Player target = acquireTarget(sl);
        if (target != null && stepCooldown <= 0) {
            beginSoulStep(sl, target);
        } else {
            globalCooldown = 16;
        }
    }

    @Nullable
    private Player acquireTarget(ServerLevel sl) {
        Vec3 anchor = arenaCenter != null ? Vec3.atCenterOf(arenaCenter) : position();
        double maxAnchorDistSq = 46.0 * 46.0;
        Player best = null;
        double bestDist = Double.MAX_VALUE;
        for (ServerPlayer p : sl.players()) {
            if (!p.isAlive() || p.isCreative() || p.isSpectator()) continue;
            if (p.position().distanceToSqr(anchor) > maxAnchorDistSq) continue;
            double d = p.distanceToSqr(this);
            if (d < bestDist) {
                bestDist = d;
                best = p;
            }
        }
        return best;
    }

    private void faceTarget(LivingEntity target) {
        double dx = target.getX() - getX();
        double dz = target.getZ() - getZ();
        float yaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
        this.setYRot(Mth.rotLerp(0.28F, this.getYRot(), yaw));
        this.yBodyRot = this.getYRot();
        this.yHeadRot = this.getYRot();
        this.getLookControl().setLookAt(target, 24.0F, 24.0F);
    }

    private void maintainCombatHover(ServerLevel sl, Player target, float speedScale) {
        strafeFlipTimer--;
        if (strafeFlipTimer <= 0) {
            strafeFlipTimer = 45 + random.nextInt(40);
            strafeDir = -strafeDir;
        }

        // Detect stalled horizontal motion or pillar collision and steer cleanly around obstacles!
        double movedSq = (getX() - lastMoveCheckX) * (getX() - lastMoveCheckX)
                + (getZ() - lastMoveCheckZ) * (getZ() - lastMoveCheckZ);
        lastMoveCheckX = getX();
        lastMoveCheckZ = getZ();
        if (this.horizontalCollision || (speedScale >= 0.8F && movedSq < 0.0012)) {
            stuckTicks++;
        } else {
            stuckTicks = Math.max(0, stuckTicks - 1);
        }

        Vec3 toTarget = new Vec3(target.getX() - getX(), 0.0, target.getZ() - getZ());
        double dist = toTarget.length();
        Vec3 forward = dist > 1e-4 ? toTarget.scale(1.0 / dist) : new Vec3(1, 0, 0);
        Vec3 right = new Vec3(-forward.z, 0.0, forward.x);

        // Press in to sweep range whenever sweep is ready & volley is on cooldown; otherwise orbit smoothly at 4..8.5m!
        boolean wantsCloseIn = sweepCooldown <= 0 && volleyCooldown > 0 && dist > 4.6;
        double radialSpeed = 0.0;
        if (dist > 8.5 || wantsCloseIn) {
            radialSpeed = 0.24;
        } else if (dist < 3.6) {
            radialSpeed = -0.17;
        } else if (noLosTicks > 10) {
            radialSpeed = 0.14;
        }

        double strafeSpeed = (noLosTicks > 10 ? 0.23 : 0.17) * strafeDir;
        Vec3 move = forward.scale(radialSpeed).add(right.scale(strafeSpeed));

        // Unstick from arena pillars or dais edges cleanly!
        double extraLift = 0.0;
        if (this.horizontalCollision || stuckTicks >= 5) {
            strafeDir = -strafeDir;
            strafeFlipTimer = 40 + random.nextInt(30);
            stuckTicks = 0;
            extraLift = 0.14;
            Vec3 unstick = right.scale(strafeDir * 0.26).add(forward.scale(-0.08));
            if (arenaCenter != null) {
                Vec3 toCenter = new Vec3(arenaCenter.getX() + 0.5 - getX(), 0, arenaCenter.getZ() + 0.5 - getZ());
                if (toCenter.lengthSqr() > 1.0) {
                    unstick = unstick.add(toCenter.normalize().scale(0.12));
                }
            }
            move = unstick;
        }

        // Gently stay within arena bounds (25m from altar)
        if (arenaCenter != null) {
            Vec3 fromCenter = new Vec3(getX() - (arenaCenter.getX() + 0.5), 0.0, getZ() - (arenaCenter.getZ() + 0.5));
            if (fromCenter.length() > 24.0) {
                move = move.add(fromCenter.normalize().scale(-0.22));
            }
        }

        move = move.scale(speedScale);

        // Hover smoothly 1.1..1.65 blocks above floor (clears 1-block dais stairs effortlessly, always <= 2 blocks!)
        double floorY = findFloorY(sl, blockPosition());
        double desiredY = Mth.clamp(target.getY() + 0.85, floorY + 1.10, floorY + 1.75);
        double vy = Mth.clamp((desiredY - getY()) * 0.20 + extraLift, -0.18, 0.22);

        this.setDeltaMovement(this.getDeltaMovement().lerp(new Vec3(move.x, vy, move.z), 0.36));
        this.hasImpulse = true;
    }

    private double findFloorY(ServerLevel sl, BlockPos pos) {
        for (int dy = 0; dy <= 6; dy++) {
            BlockPos check = pos.below(dy);
            if (!sl.getBlockState(check).getCollisionShape(sl, check).isEmpty()) {
                return check.getY() + 1.0;
            }
        }
        return arenaCenter != null ? arenaCenter.getY() : pos.getY();
    }

    private void chooseNextAction(ServerLevel sl, Player target) {
        double dist = Math.sqrt(this.distanceToSqr(target));
        boolean hasLos = hasLineOfSight(target);
        int targetBurn = SoulBurnHelper.getSoulBurnLevel(target);

        // 1. Phase 2 signature summons (Giant Purple Lantern & Dark Soul Cores)
        if (isPhase2()) {
            if (lanternCooldown <= 0 && countNearbyLanterns(sl) == 0) {
                beginGiantLanternDeploy(sl, target);
                return;
            }
            if (coreSummonCooldown <= 0 && countNearbyCores(sl) < 2) {
                beginCoreSummon(sl);
                return;
            }
        }

        // 1b. Zero-drop Soulfire Minion Summon (Phase 1: up to 2 Cindered Skeletons; Phase 2: 2 Skeletons + 1 Soul Blaze)
        int maxMinions = isPhase2() ? 3 : 2;
        if (minionSummonCooldown <= 0 && countNearbyMinions(sl) < maxMinions) {
            beginMinionSummon(sl);
            return;
        }

        // 2. Mirror Soul Burst (signature mechanic!) when player carries Soul Burn (prioritized >= 2)
        if (mirrorCooldown <= 0 && hasLos && dist <= 13.5 && (targetBurn >= 2 || (targetBurn >= 1 && random.nextFloat() < 0.50F))) {
            beginMirrorCast(sl, target);
            return;
        }

        // 3. Soul Step when player ran > 15m away OR hid behind a pillar for > 2.5s (CD 10-12s)
        if (stepCooldown <= 0 && (dist > 15.5 || noLosTicks > 50)) {
            beginSoulStep(sl, target);
            return;
        }

        // 4. Phase 2 Ground Soul Sigils (punishes standing still / pillar camping; 0 block breaking!)
        if (isPhase2() && sigilCooldown <= 0 && dist <= 22.0) {
            beginGroundSigils(sl, target);
            return;
        }

        // 5. Close-mid Soul Scythe Sweep (shield-blockable, pierces low knee walls!)
        if (sweepCooldown <= 0 && dist <= 6.5) {
            beginScytheSweep(sl);
            return;
        }

        // 6. Slow Homing Soul Fireballs (deflectable!)
        if (volleyCooldown <= 0 && dist <= 26.0 && (hasLos || noLosTicks < 20)) {
            beginFireballVolley(sl);
            return;
        }

        // Fallback if Phase 2 & player is hugging cover
        if (isPhase2() && sigilCooldown <= 10) {
            beginGroundSigils(sl, target);
        }
    }

    private void beginScytheSweep(ServerLevel sl) {
        this.entityData.set(DATA_ACTION, ACTION_SWEEP);
        this.entityData.set(DATA_ACTION_TICKS, 0);
        this.actionTimer = 0;
        this.actionDuration = 18; // 12t (0.6s) telegraph + 6t follow-through
        sl.playSound(null, blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE, 1.1F, 1.35F);
    }

    private void beginFireballVolley(ServerLevel sl) {
        this.entityData.set(DATA_ACTION, ACTION_VOLLEY);
        this.entityData.set(DATA_ACTION_TICKS, 0);
        this.actionTimer = 0;
        this.volleyFired = 0;
        this.actionDuration = isPhase2() ? 34 : 26;
        sl.playSound(null, blockPosition(), SoundEvents.BLAZE_AMBIENT, SoundSource.HOSTILE, 0.9F, 0.85F);
    }

    private void beginMirrorCast(ServerLevel sl, Player target) {
        this.entityData.set(DATA_ACTION, ACTION_MIRROR_CAST);
        this.entityData.set(DATA_ACTION_TICKS, 0);
        this.entityData.set(DATA_MIRROR_TARGET_ID, target.getId());
        this.actionTimer = 0;
        this.actionDuration = 30; // 1.5s pure-sensory telegraph!
        sl.playSound(null, getX(), getY() + 1.6, getZ(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.HOSTILE, 1.35F, 0.85F);
        sl.playSound(null, target.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.1F, 1.4F);
    }

    private void beginSoulStep(ServerLevel sl, Player target) {
        Vec3 openSpot = findOpenArenaSpot(sl, target, 6.5, 10.0, false);
        if (openSpot == null) {
            stepCooldown = 50;
            return;
        }
        this.pendingStepTarget = openSpot;
        this.entityData.set(DATA_ACTION, ACTION_SOUL_STEP);
        this.entityData.set(DATA_ACTION_TICKS, 0);
        this.actionTimer = 0;
        this.actionDuration = 16; // 0.8s preview pillar!
        sl.playSound(null, openSpot.x, openSpot.y, openSpot.z, SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE, 1.1F, 1.3F);
        PacketDistributor.sendToPlayersNear(sl, null, openSpot.x, openSpot.y, openSpot.z, 56.0,
                new SoulBurstVfxPayload(openSpot.x, openSpot.y, openSpot.z, 1.5F, SoulBurstVfxPayload.STYLE_BOSS_STEP_PREVIEW, List.of()));
    }

    private void beginGroundSigils(ServerLevel sl, Player target) {
        this.pendingSigils.clear();
        double baseY = findFloorY(sl, target.blockPosition());
        pendingSigils.add(new Vec3(target.getX(), baseY, target.getZ()));
        Vec3 vel = target.getDeltaMovement();
        Vec3 lead = new Vec3(target.getX() + Mth.clamp(vel.x * 16.0, -3.5, 3.5), baseY, target.getZ() + Mth.clamp(vel.z * 16.0, -3.5, 3.5));
        if (lead.distanceToSqr(pendingSigils.getFirst()) < 4.0) {
            double ang = random.nextDouble() * Math.PI * 2.0;
            lead = new Vec3(target.getX() + Math.cos(ang) * 3.0, baseY, target.getZ() + Math.sin(ang) * 3.0);
        }
        pendingSigils.add(lead);
        double ang2 = random.nextDouble() * Math.PI * 2.0;
        pendingSigils.add(new Vec3(target.getX() + Math.cos(ang2) * 3.4, baseY, target.getZ() + Math.sin(ang2) * 3.4));

        this.entityData.set(DATA_ACTION, ACTION_SIGILS);
        this.entityData.set(DATA_ACTION_TICKS, 0);
        this.actionTimer = 0;
        this.actionDuration = 24; // 1.2s warning!
        sl.playSound(null, target.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.25F, 0.9F);
        PacketDistributor.sendToPlayersNear(sl, null, target.getX(), baseY, target.getZ(), 56.0,
                new SoulBurstVfxPayload(target.getX(), baseY, target.getZ(), 1.7F,
                        SoulBurstVfxPayload.STYLE_BOSS_SIGIL_WARN, pendingSigils));
    }

    private void beginCoreSummon(ServerLevel sl) {
        this.entityData.set(DATA_ACTION, ACTION_SUMMON);
        this.entityData.set(DATA_ACTION_TICKS, 0);
        this.actionTimer = 0;
        this.actionDuration = 18;
        sl.playSound(null, getX(), getY() + 1.5, getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 1.1F, 0.78F);
    }

    private void beginMinionSummon(ServerLevel sl) {
        this.entityData.set(DATA_ACTION, ACTION_MINION_SUMMON);
        this.entityData.set(DATA_ACTION_TICKS, 0);
        this.actionTimer = 0;
        this.actionDuration = 20;
        sl.playSound(null, getX(), getY() + 1.5, getZ(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 1.25F, 0.85F);
        sl.playSound(null, getX(), getY() + 1.5, getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE, 1.2F, 1.15F);
    }

    private void beginGiantLanternDeploy(ServerLevel sl, Player target) {
        this.entityData.set(DATA_ACTION, ACTION_LANTERN);
        this.entityData.set(DATA_ACTION_TICKS, 0);
        this.actionTimer = 0;
        this.actionDuration = 20;
        sl.playSound(null, getX(), getY() + 1.5, getZ(), SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, SoundSource.HOSTILE, 1.35F, 0.72F);
    }

    private void tickActiveAction(ServerLevel sl, Player target, int action) {
        actionTimer++;
        this.entityData.set(DATA_ACTION_TICKS, actionTimer);

        switch (action) {
            case ACTION_SWEEP -> {
                // Smooth forward glide during 0.6s windup so sweep feels dynamic and closes distance!
                if (actionTimer < 12) {
                    Vec3 toT = new Vec3(target.getX() - getX(), 0, target.getZ() - getZ());
                    double d = toT.length();
                    if (d > 2.4) {
                        Vec3 lunge = toT.scale(0.20 / d);
                        this.setDeltaMovement(this.getDeltaMovement().lerp(new Vec3(lunge.x, 0.0, lunge.z), 0.35));
                    }
                } else {
                    this.setDeltaMovement(this.getDeltaMovement().scale(0.75));
                }
                if (actionTimer == 12) {
                    executeScytheSweep(sl);
                }
                if (actionTimer >= actionDuration) {
                    sweepCooldown = isPhase2() ? 36 : 45;
                    globalCooldown = isPhase2() ? 14 : 18;
                    cancelCurrentAction();
                }
            }
            case ACTION_VOLLEY -> {
                // Keep drifting smoothly at 60% speed while launching fireballs (no awkward freeze!)
                maintainCombatHover(sl, target, 0.60F);
                int maxShots = isPhase2() ? 3 : 2;
                if (actionTimer >= 8 && (actionTimer - 8) % 8 == 0 && volleyFired < maxShots) {
                    fireHomingSoulFireball(sl, target, volleyFired, maxShots);
                    volleyFired++;
                }
                if (actionTimer >= actionDuration) {
                    volleyCooldown = isPhase2() ? 44 : 55;
                    globalCooldown = isPhase2() ? 15 : 19;
                    cancelCurrentAction();
                }
            }
            case ACTION_MIRROR_CAST -> {
                // Intentional steady stance during 1.5s Mirror Soul Burst read window
                this.setDeltaMovement(this.getDeltaMovement().scale(0.80));
                Entity victimEntity = sl.getEntity(getMirrorTargetId());
                if (!(victimEntity instanceof LivingEntity victim) || !victim.isAlive()) {
                    mirrorCooldown = 80;
                    cancelCurrentAction();
                    return;
                }
                faceTarget(victim);
                if (actionTimer == 10 || actionTimer == 20) {
                    float pitch = actionTimer == 10 ? 1.15F : 1.5F;
                    sl.playSound(null, getX(), getY() + 1.6, getZ(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.HOSTILE, 1.3F, pitch);
                    sl.playSound(null, victim.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.1F, pitch + 0.1F);
                }
                if (actionTimer >= actionDuration) {
                    executeMirrorSoulBurst(sl, victim);
                    mirrorCooldown = isPhase2() ? 95 : 115;
                    globalCooldown = isPhase2() ? 18 : 22;
                    cancelCurrentAction();
                }
            }
            case ACTION_SOUL_STEP -> {
                this.setDeltaMovement(this.getDeltaMovement().scale(0.80));
                if (pendingStepTarget != null && actionTimer % 3 == 0) {
                    sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                            pendingStepTarget.x, pendingStepTarget.y + 0.5, pendingStepTarget.z,
                            5, 0.35, 0.8, 0.35, 0.03);
                }
                if (actionTimer >= actionDuration) {
                    if (pendingStepTarget != null) {
                        sl.sendParticles(ParticleTypes.SOUL, getX(), getY() + 1.2, getZ(), 18, 0.5, 0.9, 0.5, 0.06);
                        this.teleportTo(pendingStepTarget.x, pendingStepTarget.y + 1.15, pendingStepTarget.z);
                        sl.playSound(null, pendingStepTarget.x, pendingStepTarget.y, pendingStepTarget.z,
                                SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 0.9F, 1.3F);
                        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pendingStepTarget.x, pendingStepTarget.y + 1.2, pendingStepTarget.z,
                                20, 0.5, 0.8, 0.5, 0.06);
                    }
                    stepCooldown = 200 + random.nextInt(41); // 10-12 seconds
                    globalCooldown = 14;
                    noLosTicks = 0;
                    cancelCurrentAction();
                }
            }
            case ACTION_SIGILS -> {
                maintainCombatHover(sl, target, 0.55F);
                if (actionTimer % 4 == 0) {
                    for (Vec3 p : pendingSigils) {
                        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x, p.y + 0.1, p.z, 3, 0.65, 0.05, 0.65, 0.01);
                    }
                }
                if (actionTimer >= actionDuration) {
                    executeGroundSigils(sl);
                    sigilCooldown = 95;
                    globalCooldown = 16;
                    cancelCurrentAction();
                }
            }
            case ACTION_SUMMON -> {
                maintainCombatHover(sl, target, 0.55F);
                if (actionTimer == 12) {
                    int existing = countNearbyCores(sl);
                    int toSpawn = Math.max(0, 2 - existing);
                    for (int i = 0; i < toSpawn; i++) {
                        DarkSoulCoreEntity core = ModEntities.DARK_SOUL_CORE.get().create(sl);
                        if (core != null) {
                            float ang = (float) (i * Math.PI + random.nextDouble() * 0.8);
                            core.moveTo(getX() + Math.cos(ang) * 3.0, getY() + 1.4, getZ() + Math.sin(ang) * 3.0, getYRot(), 0);
                            core.bindBoss(this, ang);
                            sl.addFreshEntity(core);
                            sl.sendParticles(ParticleTypes.WITCH, core.getX(), core.getY() + 0.4, core.getZ(), 14, 0.3, 0.3, 0.3, 0.05);
                        }
                    }
                    sl.playSound(null, blockPosition(), SoundEvents.LANTERN_PLACE, SoundSource.HOSTILE, 1.2F, 0.72F);
                }
                if (actionTimer >= actionDuration) {
                    coreSummonCooldown = 300; // ~15s in Phase 2 for steady ember loop
                    globalCooldown = 18;
                    cancelCurrentAction();
                }
            }
            case ACTION_LANTERN -> {
                maintainCombatHover(sl, target, 0.55F);
                if (actionTimer == 14) {
                    deployGiantPurpleLantern(sl, target);
                }
                if (actionTimer >= actionDuration) {
                    lanternCooldown = 520; // ~26s
                    globalCooldown = 22;
                    cancelCurrentAction();
                }
            }
            case ACTION_MINION_SUMMON -> {
                maintainCombatHover(sl, target, 0.55F);
                if (actionTimer == 14) {
                    summonBossMinions(sl, target);
                }
                if (actionTimer >= actionDuration) {
                    minionSummonCooldown = isPhase2() ? 320 : 360; // ~16s P2 / ~18s P1
                    globalCooldown = 20;
                    cancelCurrentAction();
                }
            }
            default -> cancelCurrentAction();
        }
    }

    private void executeScytheSweep(ServerLevel sl) {
        Vec3 forward = Vec3.directionFromRotation(0.0F, this.getYRot()).normalize();
        double reach = 6.5;
        AABB box = getBoundingBox().inflate(reach, 2.2, reach);

        List<LivingEntity> victims = sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != this && e.isAlive() && !e.isSpectator() && !isAlliedTo(e));

        DamageSource meleeSrc = this.damageSources().mobAttack(this);
        List<Vec3> struck = new ArrayList<>();
        for (LivingEntity victim : victims) {
            Vec3 toVictim = new Vec3(victim.getX() - getX(), 0.0, victim.getZ() - getZ());
            double dist = toVictim.length();
            if (dist > reach || dist < 1e-4) continue;
            double dot = forward.dot(toVictim.scale(1.0 / dist));
            if (dot < 0.35) continue;

            // Shield blocks completely with ZERO Soul Burn!
            if (victim instanceof Player p && p.isBlocking() && p.isDamageSourceBlocked(meleeSrc)) {
                p.hurt(meleeSrc, 8.0F);
                sl.playSound(null, p.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0F, 1.05F);
                continue;
            }

            if (victim.hurt(ModDamageTypes.soulBurn(sl, this, this), 8.0F)) {
                SoulBurnHelper.addSoulBurnStacks(victim, 140, 1);
                double push = 0.55 * (1.0 - victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
                victim.push(toVictim.x / dist * push, 0.18, toVictim.z / dist * push);
                victim.hurtMarked = true;
                struck.add(victim.position().add(0, victim.getBbHeight() * 0.5, 0));
            }
        }

        sl.playSound(null, getX(), getY() + 1.2, getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.4F, 0.72F);
        sl.playSound(null, getX(), getY() + 1.2, getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE, 1.1F, 1.25F);
        List<Vec3> arcPts = new ArrayList<>(struck);
        if (arcPts.isEmpty()) {
            Vec3 right = new Vec3(-forward.z, 0, forward.x);
            arcPts.add(position().add(forward.scale(3.6).add(right.scale(-3.2))).add(0, 1.1, 0));
            arcPts.add(position().add(forward.scale(5.2)).add(0, 1.1, 0));
            arcPts.add(position().add(forward.scale(3.6).add(right.scale(3.2))).add(0, 1.1, 0));
        }
        PacketDistributor.sendToPlayersNear(sl, null, getX(), getY() + 1.1, getZ(), 56.0,
                new SoulBurstVfxPayload(getX(), getY() + 1.1, getZ(), 5.5F, SoulBurstVfxPayload.STYLE_BOSS_SCYTHE, arcPts));
    }

    private void fireHomingSoulFireball(ServerLevel sl, Player target, int idx, int total) {
        Vec3 origin = position().add(0, 1.75, 0);
        Vec3 aim = target.getEyePosition().subtract(0, 0.35, 0).subtract(origin);
        double spread = (idx - (total - 1) * 0.5) * 0.18;
        double cos = Math.cos(spread), sin = Math.sin(spread);
        Vec3 fanned = new Vec3(aim.x * cos - aim.z * sin, aim.y, aim.x * sin + aim.z * cos);

        SoulFireballEntity fireball = new SoulFireballEntity(sl, this, fanned);
        fireball.setPos(origin.x, origin.y, origin.z);
        fireball.setBossHoming(true, 0.52);
        sl.addFreshEntity(fireball);
        sl.playSound(null, blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1.0F, 0.95F + idx * 0.12F);
    }

    private void executeMirrorSoulBurst(ServerLevel sl, LivingEntity victim) {
        int stacks = SoulBurnHelper.getSoulBurnLevel(victim);
        double dist = Math.sqrt(this.distanceToSqr(victim));
        boolean hasLos = hasClearMirrorSight(sl, victim);

        if (stacks <= 0 || dist > 12.5 || !hasLos) {
            sl.playSound(null, getX(), getY() + 1.6, getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 1.1F, 1.15F);
            sl.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 1.6, getZ(), 12, 0.4, 0.4, 0.4, 0.04);
            return;
        }

        float dmg = 4.0F + 2.0F * stacks;
        SoulBurnHelper.clearSoulBurnEffect(victim);
        victim.hurt(ModDamageTypes.soulBurst(sl, this, this), dmg);

        double dx = victim.getX() - getX();
        double dz = victim.getZ() - getZ();
        double len = Math.max(0.01, Math.hypot(dx, dz));
        double push = 0.65 * (1.0 - victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        victim.push((dx / len) * push, 0.24, (dz / len) * push);
        victim.hurtMarked = true;

        double vx = victim.getX(), vy = victim.getY() + victim.getBbHeight() * 0.5, vz = victim.getZ();
        sl.playSound(null, vx, vy, vz, SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.HOSTILE, 1.2F, 0.82F);
        sl.playSound(null, vx, vy, vz, SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE, 1.4F, 0.95F);
        PacketDistributor.sendToPlayersNear(sl, null, vx, vy, vz, 56.0,
                new SoulBurstVfxPayload(vx, vy, vz, 2.5F + stacks * 0.6F, SoulBurstVfxPayload.STYLE_BURST,
                        List.of(position().add(0, 1.6, 0))));
    }

    private boolean hasClearMirrorSight(ServerLevel sl, LivingEntity victim) {
        Vec3 from = position().add(0, 1.85, 0);
        Vec3 to = victim.getEyePosition().subtract(0, 0.25, 0);
        HitResult hit = sl.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return hit.getType() == HitResult.Type.MISS;
    }

    private void executeGroundSigils(ServerLevel sl) {
        if (pendingSigils.isEmpty()) return;
        for (Vec3 p : pendingSigils) {
            AABB col = new AABB(p.x - 1.65, p.y - 0.5, p.z - 1.65, p.x + 1.65, p.y + 4.5, p.z + 1.65);
            List<LivingEntity> hit = sl.getEntitiesOfClass(LivingEntity.class, col,
                    e -> e != this && e.isAlive() && !e.isSpectator() && !isAlliedTo(e));
            for (LivingEntity victim : hit) {
                double dx = victim.getX() - p.x;
                double dz = victim.getZ() - p.z;
                if (dx * dx + dz * dz <= 1.7 * 1.7) {
                    if (victim.hurt(ModDamageTypes.soulBurn(sl, this, this), 7.0F)) {
                        SoulBurnHelper.addSoulBurnStacks(victim, 140, 1);
                        victim.push(0.0, 0.26, 0.0);
                        victim.hurtMarked = true;
                    }
                }
            }
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x, p.y + 1.4, p.z, 26, 0.65, 1.35, 0.65, 0.05);
            sl.playSound(null, p.x, p.y, p.z, SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE, 1.15F, 1.1F);
        }
        Vec3 first = pendingSigils.getFirst();
        PacketDistributor.sendToPlayersNear(sl, null, first.x, first.y, first.z, 56.0,
                new SoulBurstVfxPayload(first.x, first.y, first.z, 1.7F,
                        SoulBurstVfxPayload.STYLE_BOSS_SIGIL_ERUPT, new ArrayList<>(pendingSigils)));
    }

    private void deployGiantPurpleLantern(ServerLevel sl, Player target) {
        Vec3 spot = findOpenArenaSpot(sl, target, 4.5, 9.5, true);
        if (spot == null) {
            spot = arenaCenter != null
                    ? Vec3.atCenterOf(arenaCenter).add(0, 1.0, 0)
                    : position();
        }
        SovereignLanternEntity lantern = ModEntities.SOVEREIGN_LANTERN.get().create(sl);
        if (lantern != null) {
            lantern.moveTo(spot.x, spot.y + 0.65, spot.z, 0.0F, 0.0F);
            lantern.bindBoss(this);
            sl.addFreshEntity(lantern);
            sl.playSound(null, spot.x, spot.y, spot.z, SoundEvents.LANTERN_PLACE, SoundSource.HOSTILE, 1.5F, 0.6F);
            sl.sendParticles(ParticleTypes.WITCH, spot.x, spot.y + 1.0, spot.z, 28, 0.6, 0.7, 0.6, 0.08);
        }
    }

    @Nullable
    private Vec3 findOpenArenaSpot(ServerLevel sl, Player target, double minDist, double maxDist, boolean preferCenter) {
        Vec3 anchor = arenaCenter != null ? Vec3.atCenterOf(arenaCenter) : position();
        Vec3 playerLook = target.getLookAngle().multiply(1, 0, 1);
        if (playerLook.lengthSqr() > 1e-4) playerLook = playerLook.normalize();

        for (int attempt = 0; attempt < 18; attempt++) {
            double ang = random.nextDouble() * Math.PI * 2.0;
            double r = preferCenter ? (2.5 + random.nextDouble() * 5.5) : (minDist + random.nextDouble() * (maxDist - minDist));
            Vec3 origin = preferCenter ? anchor : target.position();
            double cx = origin.x + Math.cos(ang) * r;
            double cz = origin.z + Math.sin(ang) * r;

            if (Math.hypot(cx - anchor.x, cz - anchor.z) > 15.5) continue;

            if (!preferCenter && playerLook.lengthSqr() > 0.5) {
                Vec3 dirFromPlayer = new Vec3(cx - target.getX(), 0, cz - target.getZ()).normalize();
                if (dirFromPlayer.dot(playerLook) < -0.55) continue;
            }

            BlockPos col = BlockPos.containing(cx, anchor.y + 2, cz);
            double floorY = findFloorY(sl, col);
            BlockPos foot = BlockPos.containing(cx, floorY, cz);
            if (sl.isEmptyBlock(foot) && sl.isEmptyBlock(foot.above()) && sl.isEmptyBlock(foot.above(2))) {
                return new Vec3(foot.getX() + 0.5, floorY, foot.getZ() + 0.5);
            }
        }
        return null;
    }

    private void summonBossMinions(ServerLevel sl, Player target) {
        int curSkeletons = sl.getEntitiesOfClass(CinderedSkeletonEntity.class, getBoundingBox().inflate(48.0),
                e -> e.isAlive() && e.isBossMinion()).size();
        int curBlazes = sl.getEntitiesOfClass(SoulBlazeEntity.class, getBoundingBox().inflate(48.0),
                e -> e.isAlive() && e.isBossMinion()).size();

        int skelsToSpawn = Math.max(0, 2 - curSkeletons);
        for (int i = 0; i < skelsToSpawn; i++) {
            Vec3 spot = findOpenArenaSpot(sl, target, 4.5, 10.0, false);
            if (spot == null) {
                double ang = random.nextDouble() * Math.PI * 2.0;
                spot = new Vec3(getX() + Math.cos(ang) * 3.2, findFloorY(sl, blockPosition()), getZ() + Math.sin(ang) * 3.2);
            }
            CinderedSkeletonEntity sk = ModEntities.CINDERED_SKELETON.get().create(sl);
            if (sk != null) {
                sk.moveTo(spot.x, spot.y, spot.z, getYRot(), 0.0F);
                sk.configureAsBossMinion();
                sk.setTarget(target);
                sl.addFreshEntity(sk);
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, spot.x, spot.y + 0.9, spot.z, 18, 0.4, 0.6, 0.4, 0.05);
                sl.sendParticles(ParticleTypes.REVERSE_PORTAL, spot.x, spot.y + 0.9, spot.z, 12, 0.35, 0.5, 0.35, 0.06);
            }
        }

        // Phase 2 also calls 1 escort Soul Blaze minion (zero item drops, 5 Soul Embers on Soul-Burned kill!)
        if (isPhase2() && curBlazes < 1) {
            Vec3 spot = findOpenArenaSpot(sl, target, 5.5, 11.0, false);
            if (spot == null) {
                spot = new Vec3(getX(), getY() + 0.5, getZ());
            }
            SoulBlazeEntity blaze = ModEntities.SOUL_BLAZE.get().create(sl);
            if (blaze != null) {
                blaze.moveTo(spot.x, spot.y + 0.5, spot.z, getYRot(), 0.0F);
                blaze.configureAsBossMinion();
                blaze.setTarget(target);
                sl.addFreshEntity(blaze);
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, spot.x, spot.y + 1.1, spot.z, 22, 0.45, 0.65, 0.45, 0.06);
                sl.sendParticles(ParticleTypes.WITCH, spot.x, spot.y + 1.1, spot.z, 14, 0.4, 0.5, 0.4, 0.05);
            }
        }

        sl.playSound(null, blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE, 1.35F, 1.1F);
    }

    private int countNearbyMinions(ServerLevel sl) {
        int skels = sl.getEntitiesOfClass(CinderedSkeletonEntity.class, getBoundingBox().inflate(48.0),
                e -> e.isAlive() && e.isBossMinion()).size();
        int blazes = sl.getEntitiesOfClass(SoulBlazeEntity.class, getBoundingBox().inflate(48.0),
                e -> e.isAlive() && e.isBossMinion()).size();
        return skels + blazes;
    }

    private int countNearbyCores(ServerLevel sl) {
        return sl.getEntitiesOfClass(DarkSoulCoreEntity.class, getBoundingBox().inflate(36.0), Entity::isAlive).size();
    }

    private int countNearbyLanterns(ServerLevel sl) {
        return sl.getEntitiesOfClass(SovereignLanternEntity.class, getBoundingBox().inflate(40.0), Entity::isAlive).size();
    }

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide && level() instanceof ServerLevel sl) {
            this.bossEvent.setProgress(0.0F);
            if (!rewardChestPlaced) {
                rewardChestPlaced = true;
                // Clean up active enemy summons & summoned minions on defeat (zero drops!)
                for (DarkSoulCoreEntity core : sl.getEntitiesOfClass(DarkSoulCoreEntity.class, getBoundingBox().inflate(56.0))) {
                    core.discard();
                }
                for (SovereignLanternEntity lantern : sl.getEntitiesOfClass(SovereignLanternEntity.class, getBoundingBox().inflate(56.0))) {
                    lantern.discard();
                }
                for (CinderedSkeletonEntity sk : sl.getEntitiesOfClass(CinderedSkeletonEntity.class, getBoundingBox().inflate(56.0),
                        CinderedSkeletonEntity::isBossMinion)) {
                    sl.sendParticles(ParticleTypes.SOUL, sk.getX(), sk.getY() + 0.9, sk.getZ(), 10, 0.3, 0.4, 0.3, 0.04);
                    sk.discard();
                }
                for (SoulBlazeEntity bl : sl.getEntitiesOfClass(SoulBlazeEntity.class, getBoundingBox().inflate(56.0),
                        SoulBlazeEntity::isBossMinion)) {
                    sl.sendParticles(ParticleTypes.SOUL, bl.getX(), bl.getY() + 1.0, bl.getZ(), 12, 0.35, 0.45, 0.35, 0.04);
                    bl.discard();
                }

                spawnRewardChest(sl, source);

                PacketDistributor.sendToPlayersNear(sl, null, getX(), getY() + 1.5, getZ(), 64.0,
                        new SoulBurstVfxPayload(getX(), getY() + 1.5, getZ(), 9.0F, SoulBurstVfxPayload.STYLE_SUPER_BURST, List.of()));
                sl.playSound(null, getX(), getY() + 1.5, getZ(), SoundEvents.WITHER_DEATH, SoundSource.HOSTILE, 1.3F, 0.9F);
            }
        }
        super.die(source);
    }

    /**
     * Manifests a loot-filled reward chest safely on the floor where the Boss falls (never overwriting the Altar,
     * bedrock, existing chests/block entities, or non-air/non-fluid support blocks). If no safe chest location exists,
     * drops the rolled loot table directly so first-kill rewards are never lost.
     */
    private void spawnRewardChest(ServerLevel sl, DamageSource source) {
        Player killerPlayer = resolveKillerPlayer(sl, source);
        UUID killerUuid = killerPlayer != null ? killerPlayer.getUUID() : null;

        SoulSovereignSavedData savedData = SoulSovereignSavedData.get(sl.getServer());
        boolean firstDefeat = savedData.isFirstDefeat(killerUuid);
        ResourceKey<LootTable> lootKey = firstDefeat ? FIRST_KILL_CHEST_LOOT : REPEAT_KILL_CHEST_LOOT;

        BlockPos spot = findSafeChestSpot(sl, blockPosition());
        if (spot != null) {
            BlockPos below = spot.below();
            BlockState belowState = sl.getBlockState(below);
            if (!belowState.isFaceSturdy(sl, below, Direction.UP)
                    && (belowState.isAir() || !belowState.getFluidState().isEmpty())) {
                sl.setBlock(below, Blocks.POLISHED_BLACKSTONE.defaultBlockState(), Block.UPDATE_ALL);
            }

            Direction facing = Direction.SOUTH;
            if (killerPlayer != null) {
                double dx = killerPlayer.getX() - (spot.getX() + 0.5);
                double dz = killerPlayer.getZ() - (spot.getZ() + 0.5);
                facing = Direction.getNearest(dx, 0.0, dz);
                if (facing.getAxis() == Direction.Axis.Y) {
                    facing = Direction.SOUTH;
                }
            }

            BlockState chestState = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing);
            if (sl.setBlock(spot, chestState, Block.UPDATE_ALL)
                    && sl.getBlockEntity(spot) instanceof ChestBlockEntity chest) {
                chest.setLootTable(lootKey, sl.random.nextLong());
                chest.setChanged();
                savedData.recordDefeat(killerUuid);

                double cx = spot.getX() + 0.5, cy = spot.getY() + 0.6, cz = spot.getZ() + 0.5;
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, cx, cy, cz, firstDefeat ? 36 : 22, 0.5, 0.5, 0.5, 0.06);
                sl.sendParticles(ParticleTypes.SOUL, cx, cy + 0.3, cz, firstDefeat ? 18 : 10, 0.45, 0.45, 0.45, 0.04);
                sl.playSound(null, spot, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.4F, firstDefeat ? 1.45F : 1.15F);
                sl.playSound(null, spot, SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 1.1F, 0.85F);
                return;
            }
        }

        // Safe fallback: if every nearby block is occupied/indestructible, drop the chest loot table directly!
        LootTable table = sl.getServer().reloadableRegistries().getLootTable(lootKey);
        LootParams.Builder params = new LootParams.Builder(sl)
                .withParameter(LootContextParams.ORIGIN, position().add(0, 0.8, 0));
        if (killerPlayer != null) {
            params.withParameter(LootContextParams.THIS_ENTITY, killerPlayer);
            params.withLuck(killerPlayer.getLuck());
        }
        for (net.minecraft.world.item.ItemStack drop : table.getRandomItems(params.create(LootContextParamSets.CHEST))) {
            if (!drop.isEmpty()) {
                this.spawnAtLocation(drop, 0.8F);
            }
        }
        savedData.recordDefeat(killerUuid);
        sl.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.4F, firstDefeat ? 1.45F : 1.15F);
    }

    @Nullable
    private Player resolveKillerPlayer(ServerLevel sl, DamageSource source) {
        if (source.getEntity() instanceof Player p && !p.isSpectator()) {
            return p;
        }
        if (this.getKillCredit() instanceof Player p && !p.isSpectator()) {
            return p;
        }
        if (this.lastHurtByPlayer != null && !this.lastHurtByPlayer.isSpectator()) {
            return this.lastHurtByPlayer;
        }
        Player survival = sl.getNearestPlayer(getX(), getY(), getZ(), 36.0, true);
        if (survival != null) {
            return survival;
        }
        // Fallback for Creative-mode testing while still strictly excluding Spectators
        Player best = null;
        double bestDist = 36.0 * 36.0;
        for (ServerPlayer p : sl.players()) {
            if (!p.isAlive() || p.isSpectator()) continue;
            double d = p.distanceToSqr(this);
            if (d < bestDist) {
                bestDist = d;
                best = p;
            }
        }
        return best;
    }

    @Nullable
    private BlockPos findSafeChestSpot(ServerLevel sl, BlockPos origin) {
        // Drop vertically onto the nearest sturdy floor first so chest never floats in mid-air
        BlockPos grounded = origin;
        for (int dy = 0; dy <= 8; dy++) {
            BlockPos check = origin.below(dy);
            BlockPos belowPos = check.below();
            if (sl.getBlockState(belowPos).isFaceSturdy(sl, belowPos, Direction.UP)) {
                grounded = check;
                break;
            }
        }

        // Pass 1: strongly prefer positions already resting on sturdy ground
        for (int r = 0; r <= 4; r++) {
            for (int dy : new int[]{0, 1, -1}) {
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                        BlockPos cand = grounded.offset(dx, dy, dz);
                        if (canPlaceRewardChest(sl, cand, true)) {
                            return cand;
                        }
                    }
                }
            }
        }

        // Pass 2: allow placing a blackstone pedestal beneath the chest ONLY if below is pure air or fluid
        for (int r = 0; r <= 4; r++) {
            for (int dy : new int[]{0, 1, -1}) {
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                        BlockPos cand = grounded.offset(dx, dy, dz);
                        if (canPlaceRewardChest(sl, cand, false)) {
                            return cand;
                        }
                    }
                }
            }
        }
        return null;
    }

    private static boolean canPlaceRewardChest(ServerLevel sl, BlockPos pos, boolean requireSturdyBelow) {
        if (pos.getY() < sl.getMinBuildHeight() + 1 || pos.getY() >= sl.getMaxBuildHeight() - 1) {
            return false;
        }
        BlockState here = sl.getBlockState(pos);
        if (here.hasBlockEntity() || here.getDestroySpeed(sl, pos) < 0.0F) return false;
        if (!here.isAir() && !here.canBeReplaced()) return false;
        if (here.is(ModBlocks.CRYING_SOUL_ALTAR.get()) || here.is(Blocks.CHEST)) return false;

        BlockPos belowPos = pos.below();
        BlockState below = sl.getBlockState(belowPos);
        if (below.is(ModBlocks.CRYING_SOUL_ALTAR.get()) || below.is(Blocks.CHEST)) return false;
        // Avoid placing directly adjacent to an existing chest so it never merges into a double chest
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (sl.getBlockState(pos.relative(dir)).is(Blocks.CHEST)) {
                return false;
            }
        }
        if (below.isFaceSturdy(sl, belowPos, Direction.UP)) {
            return true;
        }
        if (requireSturdyBelow) {
            return false;
        }
        return !below.hasBlockEntity()
                && below.getDestroySpeed(sl, belowPos) >= 0.0F
                && (below.isAir() || !below.getFluidState().isEmpty());
    }

    @Override
    protected SoundEvent getAmbientSound() { return SoundEvents.WITHER_AMBIENT; }
    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.WITHER_HURT; }
    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.WITHER_DEATH; }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Carapace", isCarapaceIntact());
        tag.putInt("Brittleness", getBrittleness());
        tag.putInt("ExposedTicks", getExposedTicks());
        tag.putBoolean("Phase2", isPhase2());
        tag.putBoolean("RewardChestPlaced", rewardChestPlaced);
        if (arenaCenter != null) {
            tag.putInt("ArenaX", arenaCenter.getX());
            tag.putInt("ArenaY", arenaCenter.getY());
            tag.putInt("ArenaZ", arenaCenter.getZ());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Carapace")) this.entityData.set(DATA_CARAPACE, tag.getBoolean("Carapace"));
        this.entityData.set(DATA_BRITTLENESS, tag.getInt("Brittleness"));
        this.entityData.set(DATA_EXPOSED_TICKS, tag.getInt("ExposedTicks"));
        this.entityData.set(DATA_PHASE2, tag.getBoolean("Phase2"));
        this.rewardChestPlaced = tag.getBoolean("RewardChestPlaced");
        if (tag.contains("ArenaX")) {
            this.arenaCenter = new BlockPos(tag.getInt("ArenaX"), tag.getInt("ArenaY"), tag.getInt("ArenaZ"));
        }
        if (this.hasCustomName()) {
            this.bossEvent.setName(this.getDisplayName());
        }
    }
}
