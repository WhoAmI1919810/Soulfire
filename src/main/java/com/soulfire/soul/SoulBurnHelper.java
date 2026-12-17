package com.soulfire.soul;

import com.soulfire.SoulfireMod;
import com.soulfire.entity.CinderedSkeletonEntity;
import com.soulfire.entity.SoulBlazeEntity;
import com.soulfire.entity.SoulSovereignEntity;
import com.soulfire.network.SoulBurstVfxPayload;
import com.soulfire.network.SyncSoulBurnPayload;
import com.soulfire.registry.ModAttachments;
import com.soulfire.registry.ModDamageTypes;
import com.soulfire.registry.ModMobEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Authoritative helper for SM-1:
 * - Stackable Soul Burn (魂燃, MobEffect {@code soulfire:soul_burn}):
 *     * Level stacks via Deployed Soul Lantern (+1/shot), Soul Aspect (+level), Soul Arrow (+1),
 *       Soul Fireball (+1/+2), Soul Flint & Steel (+1), and Soul TNT (+1) up to {@link #MAX_STACKED_SOUL_BURN_LEVEL}.
 *     * Breaks fire immunity against Soul Fire so fire-immune mobs take continuous Soul Fire DoT.
 *     * Soul Burst deals {@code 5 + 1.5 * level} primary damage, plus an AoE shockwave within
 *       {@code 1 + level} blocks (+1.5m on Soul Soil) dealing {@code 0.5 * level} damage with radial pushback,
 *       counting all primary + AoE damage toward total damage dealt and clearing Soul Burn on all damaged entities!
 * - Soul Fire Ignition ({@code soulFireTicks}): blue Soul Fire flames on entity body + continuous DoT.
 * - Soul-Ignited TNT ({@code soulTnt}): non-destructive detonation applying Soul Burn in blast radius.
 */
public final class SoulBurnHelper {
    public static final int BURST_COOLDOWN_TICKS = 30;
    public static final int MAX_STACKED_SOUL_BURN_LEVEL = 12; // amplifier 0..11
    public static final double MAX_BURST_RADIUS = 24.0;
    public static final double SOUL_SOIL_BONUS_RADIUS = 1.5;
    public static final int TOWER_GUARD_SPAWN_RADIUS = 48;

    private static final ResourceKey<Structure> CRYING_SOUL_TOWER_KEY = ResourceKey.create(
            Registries.STRUCTURE,
            ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "crying_soul_tower")
    );

    /**
     * Restricts natural spawns of Soul Blaze and Cindered Skeleton exclusively to:
     * 1) {@link Biomes#SOUL_SAND_VALLEY}, OR
     * 2) within {@link #TOWER_GUARD_SPAWN_RADIUS} blocks of a valid {@code soulfire:crying_soul_tower} structure
     *    in any Nether biome (scanning only already-loaded chunks so worldgen/spawning never deadlocks).
     */
    public static boolean isValidTowerGuardSpawn(ServerLevelAccessor level, MobSpawnType spawnType, BlockPos pos) {
        if (spawnType != MobSpawnType.NATURAL && spawnType != MobSpawnType.CHUNK_GENERATION) {
            return true;
        }
        if (level.getBiome(pos).is(Biomes.SOUL_SAND_VALLEY)) {
            return true;
        }
        if (!(level instanceof ServerLevel sl)) {
            return false;
        }
        Structure tower = sl.registryAccess()
                .lookup(Registries.STRUCTURE)
                .flatMap(lookup -> lookup.get(CRYING_SOUL_TOWER_KEY))
                .map(Holder::value)
                .orElse(null);
        if (tower == null) {
            return false;
        }
        int chunkRadius = (TOWER_GUARD_SPAWN_RADIUS + 32) >> 4;
        int baseCx = pos.getX() >> 4;
        int baseCz = pos.getZ() >> 4;
        for (int cx = baseCx - chunkRadius; cx <= baseCx + chunkRadius; cx++) {
            for (int cz = baseCz - chunkRadius; cz <= baseCz + chunkRadius; cz++) {
                LevelChunk chunk = sl.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                StructureStart start = chunk.getStartForStructure(tower);
                if (start != null && start.isValid()
                        && start.getBoundingBox().inflatedBy(TOWER_GUARD_SPAWN_RADIUS).isInside(pos)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean isFireImmuneEntity(LivingEntity entity) {
        return entity.fireImmune() || entity.hasEffect(MobEffects.FIRE_RESISTANCE);
    }

    /** Returns 1-based Soul Burn level (0 if not afflicted). */
    public static int getSoulBurnLevel(Entity entity) {
        if (!(entity instanceof LivingEntity living)) return 0;
        MobEffectInstance eff = living.getEffect(ModMobEffects.SOUL_BURN);
        return eff != null ? eff.getAmplifier() + 1 : 0;
    }

    /** True if the entity currently has the {@code soulfire:soul_burn} status effect. */
    public static boolean hasSoulBurn(Entity entity) {
        return getSoulBurnLevel(entity) > 0;
    }

    /** Alias for {@link #hasSoulBurn(Entity)}. */
    public static boolean isSoulBurning(Entity entity) {
        return hasSoulBurn(entity);
    }

    /** True if the entity is currently burning with blue Soul Fire flames. */
    public static boolean isOnSoulFire(Entity entity) {
        if (!entity.hasData(ModAttachments.SOUL_BURN.get())) return false;
        return entity.getData(ModAttachments.SOUL_BURN.get()).getSoulFireTicks() > 0;
    }

    public static int getSoulFireTicks(Entity entity) {
        if (!entity.hasData(ModAttachments.SOUL_BURN.get())) return 0;
        return entity.getData(ModAttachments.SOUL_BURN.get()).getSoulFireTicks();
    }

    public static boolean isSoulArrow(AbstractArrow arrow) {
        if (!arrow.hasData(ModAttachments.SOUL_BURN.get())) return false;
        return arrow.getData(ModAttachments.SOUL_BURN.get()).isSoulArrow();
    }

    public static int getSoulFlameLevel(AbstractArrow arrow) {
        if (!arrow.hasData(ModAttachments.SOUL_BURN.get())) return 0;
        return arrow.getData(ModAttachments.SOUL_BURN.get()).getSoulFlameLevel();
    }

    public static boolean isSoulTnt(Entity entity) {
        if (!(entity instanceof PrimedTnt)) return false;
        if (!entity.hasData(ModAttachments.SOUL_BURN.get())) return false;
        return entity.getData(ModAttachments.SOUL_BURN.get()).isSoulTnt();
    }

    public static boolean isReinforced(Entity entity, @Nullable SoulBurnData data) {
        if (data != null && data.isReinforced()) return true;
        return getSoulBurnLevel(entity) >= 2;
    }

    public static void markSoulArrow(AbstractArrow arrow) {
        markSoulArrow(arrow, 0);
    }

    public static void markSoulArrow(AbstractArrow arrow, int soulFlameLevel) {
        SoulBurnData data = arrow.getData(ModAttachments.SOUL_BURN.get());
        boolean changed = !data.isSoulArrow();
        if (soulFlameLevel > data.getSoulFlameLevel()) {
            data.setSoulFlameLevel(soulFlameLevel);
            changed = true;
        }
        if (changed) {
            data.setSoulArrow(true);
            arrow.clearFire();
            syncToTracking(arrow, data, true);
        }
    }

    /**
     * Checks if {@code target} currently has {@code soulfire:soul_ward} (level {@code p = amplifier + 1}).
     * If so, blocks the incoming Soul Burn stack attempt by deducting {@code max(0, 20 - 5p)} seconds
     * from Soul Ward's remaining duration (with a 2s debounce for continuous environmental Soul Fire
     * and a 2-tick guard against double deduction from a single hit).
     */
    public static boolean tryBlockSoulBurnWithWard(LivingEntity target, boolean environmental) {
        if (target.level().isClientSide) return target.hasEffect(ModMobEffects.SOUL_WARD);
        MobEffectInstance ward = target.getEffect(ModMobEffects.SOUL_WARD);
        if (ward == null) return false;

        long now = target.level().getGameTime();
        SoulBurnData data = target.getData(ModAttachments.SOUL_BURN.get());
        if (environmental) {
            if (now - data.getLastWardEnvBlockTick() < 40L) {
                return true;
            }
            data.setLastWardEnvBlockTick(now);
        } else {
            if (now - data.getLastWardDeductTick() < 2L) {
                return true;
            }
            data.setLastWardDeductTick(now);
        }

        int p = ward.getAmplifier() + 1;
        int costTicks = Math.max(0, (20 - 5 * p) * 20);
        boolean shattered = false;
        if (!ward.isInfiniteDuration() && costTicks > 0) {
            int nextDur = ward.getDuration() - costTicks;
            target.removeEffect(ModMobEffects.SOUL_WARD);
            if (nextDur > 0) {
                target.addEffect(new MobEffectInstance(
                        ModMobEffects.SOUL_WARD, nextDur, ward.getAmplifier(),
                        ward.isAmbient(), ward.isVisible(), ward.showIcon()));
            } else {
                shattered = true;
            }
        }

        if (target.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.WITCH,
                    target.getX(), target.getY() + target.getBbHeight() * 0.55, target.getZ(),
                    shattered ? 16 : 8, 0.35, 0.4, 0.35, 0.04);
            sl.playSound(null, target.blockPosition(),
                    shattered ? SoundEvents.GLASS_BREAK : SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.PLAYERS, 0.7F, shattered ? 1.35F : 1.55F);
        }
        return true;
    }

    /**
     * Stacks {@code stacksToAdd} levels onto the target's {@code soulfire:soul_burn} status effect
     * (orbiting blue particles, NO blue flames!) and refreshes duration.
     * Example: hit twice by Deployed Soul Lantern -> Level 2 (amplifier 1).
     */
    public static void addSoulBurnStacks(LivingEntity target, int durationTicks, int stacksToAdd) {
        if (target.level().isClientSide || durationTicks <= 0 || stacksToAdd <= 0) return;
        if (tryBlockSoulBurnWithWard(target, false)) return;

        if (target instanceof SoulBlazeEntity blaze) {
            blaze.onSoulIgnited();
        }
        if (target instanceof CinderedSkeletonEntity cindered && cindered.isAshPile()) {
            cindered.purifyFromAsh(null);
            return;
        }

        MobEffectInstance existing = target.getEffect(ModMobEffects.SOUL_BURN);
        int currentLevel = existing != null ? existing.getAmplifier() + 1 : 0;
        int nextLevel = Math.min(MAX_STACKED_SOUL_BURN_LEVEL, Math.max(currentLevel, currentLevel + stacksToAdd));
        int nextAmp = Math.max(0, nextLevel - 1);
        int mergedDur = existing != null ? Math.max(existing.getDuration(), durationTicks) : durationTicks;

        target.addEffect(new MobEffectInstance(ModMobEffects.SOUL_BURN, mergedDur, nextAmp, false, true, true));

        SoulBurnData data = target.getData(ModAttachments.SOUL_BURN.get());
        syncToTracking(target, data, true);
    }

    /**
     * Ensures the target has at least {@code minLevel} of {@code soulfire:soul_burn} without infinitely stacking
     * on continuous environmental ticks (e.g. standing in Soul-Flint-lit Soul Fire).
     */
    public static void ensureSoulBurnEffect(LivingEntity target, int durationTicks, int minLevel) {
        if (target.level().isClientSide || durationTicks <= 0 || minLevel <= 0) return;
        if (tryBlockSoulBurnWithWard(target, true)) return;

        if (target instanceof SoulBlazeEntity blaze) {
            blaze.onSoulIgnited();
        }
        if (target instanceof CinderedSkeletonEntity cindered && cindered.isAshPile()) {
            cindered.purifyFromAsh(null);
            return;
        }

        MobEffectInstance existing = target.getEffect(ModMobEffects.SOUL_BURN);
        int currentLevel = existing != null ? existing.getAmplifier() + 1 : 0;
        int nextLevel = Math.max(currentLevel, Math.min(MAX_STACKED_SOUL_BURN_LEVEL, minLevel));
        int nextAmp = Math.max(0, nextLevel - 1);
        int mergedDur = existing != null ? Math.max(existing.getDuration(), durationTicks) : durationTicks;

        target.addEffect(new MobEffectInstance(ModMobEffects.SOUL_BURN, mergedDur, nextAmp, false, true, true));

        SoulBurnData data = target.getData(ModAttachments.SOUL_BURN.get());
        syncToTracking(target, data, false);
    }

    /**
     * Ignites the target with blue Soul Fire flames (NO {@code soulfire:soul_burn} status effect!).
     * Fire-immune entities are immune UNLESS they are currently afflicted with Soul Burn.
     */
    public static void applySoulFire(LivingEntity target, int durationTicks, boolean reinforced) {
        if (target.level().isClientSide || durationTicks <= 0) return;
        if (target.hasEffect(ModMobEffects.SOUL_WARD)) return;

        if (target instanceof CinderedSkeletonEntity cindered && cindered.isAshPile()) {
            cindered.purifyFromAsh(null);
            return;
        }

        // Fire-immune entities are immune to Soul Fire unless afflicted with Soul Burn!
        if (isFireImmuneEntity(target) && !hasSoulBurn(target)) {
            return;
        }

        if (target instanceof SoulBlazeEntity blaze) {
            blaze.onSoulIgnited();
        }

        SoulBurnData data = target.getData(ModAttachments.SOUL_BURN.get());
        int nextTicks = Math.max(data.getSoulFireTicks(), durationTicks);
        data.setSoulFireTicks(nextTicks);
        if (reinforced) {
            data.setReinforced(true);
        }
        target.clearFire();
        syncToTracking(target, data, false);
    }

    /**
     * Stacks {@code stacksToAdd} levels of {@code soulfire:soul_burn} AND applies blue Soul Fire ignition.
     * Because Soul Burn is applied first, fire-immune mobs are immediately susceptible to the Soul Fire DoT!
     */
    public static void applySoulBurnAndFire(LivingEntity target, int durationTicks, int stacksToAdd, boolean reinforcedFire) {
        applySoulBurnAndFire(target, durationTicks, durationTicks, stacksToAdd, reinforcedFire);
    }

    public static final int SOUL_ASPECT_MIN_REFRESH_TICKS = 40; // 2.0 seconds floor when stacking onto existing Soul Burn

    /**
     * Soul Aspect (灵魂火焰附加) Soul Burn stacking rule:
     * - If the target does NOT currently have Soul Burn: applies {@code initialBurnTicks} with {@code stacksToAdd}.
     * - If the target ALREADY has Soul Burn: stacks {@code +stacksToAdd} levels WITHOUT refreshing its duration;
     *   if remaining duration is less than 2 seconds (40 ticks), refreshes duration up to 2 seconds (40 ticks).
     * Also ignites blue Soul Fire flames for {@code fireDurationTicks}.
     */
    public static void applySoulAspectBurnAndFire(LivingEntity target, int initialBurnTicks, int fireDurationTicks,
                                                  int stacksToAdd, boolean reinforcedFire) {
        if (target.level().isClientSide || initialBurnTicks <= 0 || stacksToAdd <= 0) return;
        if (tryBlockSoulBurnWithWard(target, false)) return;

        if (target instanceof SoulBlazeEntity blaze) {
            blaze.onSoulIgnited();
        }
        if (target instanceof CinderedSkeletonEntity cindered && cindered.isAshPile()) {
            cindered.purifyFromAsh(null);
            return;
        }

        MobEffectInstance existing = target.getEffect(ModMobEffects.SOUL_BURN);
        int currentLevel = existing != null ? existing.getAmplifier() + 1 : 0;
        int nextLevel = Math.min(MAX_STACKED_SOUL_BURN_LEVEL, Math.max(currentLevel, currentLevel + stacksToAdd));
        int nextAmp = Math.max(0, nextLevel - 1);
        int nextDur = existing == null
                ? initialBurnTicks
                : Math.max(existing.getDuration(), SOUL_ASPECT_MIN_REFRESH_TICKS);

        target.addEffect(new MobEffectInstance(ModMobEffects.SOUL_BURN, nextDur, nextAmp, false, true, true));

        SoulBurnData data = target.getData(ModAttachments.SOUL_BURN.get());
        syncToTracking(target, data, true);

        if (target.isAlive() && fireDurationTicks > 0) {
            applySoulFire(target, fireDurationTicks, reinforcedFire || getSoulBurnLevel(target) >= 2);
        }
    }

    /**
     * Stacks {@code stacksToAdd} levels of {@code soulfire:soul_burn} with {@code burnDurationTicks}
     * AND applies blue Soul Fire ignition with {@code fireDurationTicks}.
     */
    public static void applySoulBurnAndFire(LivingEntity target, int burnDurationTicks, int fireDurationTicks,
                                            int stacksToAdd, boolean reinforcedFire) {
        addSoulBurnStacks(target, burnDurationTicks, stacksToAdd);
        if (target.isAlive() && fireDurationTicks > 0) {
            applySoulFire(target, fireDurationTicks, reinforcedFire || getSoulBurnLevel(target) >= 2);
        }
    }

    /**
     * Removes the {@code soulfire:soul_burn} status effect.
     * If the entity is fire-immune, any lingering Soul Fire flames are also extinguished immediately.
     */
    public static void clearSoulBurnEffect(LivingEntity target) {
        if (target.level().isClientSide) return;
        boolean removed = target.removeEffect(ModMobEffects.SOUL_BURN);
        boolean clearedFire = false;
        if (target.hasData(ModAttachments.SOUL_BURN.get())) {
            SoulBurnData data = target.getData(ModAttachments.SOUL_BURN.get());
            if (isFireImmuneEntity(target) && data.getSoulFireTicks() > 0) {
                data.setSoulFireTicks(0);
                data.setReinforced(false);
                clearedFire = true;
            }
            if (removed || clearedFire) {
                syncToTracking(target, data, true);
            }
        } else if (removed) {
            syncToTracking(target, target.getData(ModAttachments.SOUL_BURN.get()), true);
        }
    }

    /**
     * Clears both {@code soulfire:soul_burn} status effect AND blue Soul Fire flames (used by Soul Ward).
     */
    public static void clearAllSoulStates(LivingEntity target) {
        if (target.level().isClientSide) return;
        boolean removed = target.removeEffect(ModMobEffects.SOUL_BURN);
        boolean hadFire = false;
        if (target.hasData(ModAttachments.SOUL_BURN.get())) {
            SoulBurnData data = target.getData(ModAttachments.SOUL_BURN.get());
            if (data.getSoulFireTicks() > 0 || data.isReinforced()) {
                data.setSoulFireTicks(0);
                data.setReinforced(false);
                hadFire = true;
            }
            if (removed || hadFire) {
                syncToTracking(target, data, true);
            }
        } else if (removed) {
            syncToTracking(target, target.getData(ModAttachments.SOUL_BURN.get()), true);
        }
    }

    /**
     * Converts a {@link Blocks#TNT} block into a non-destructive Soul-Ignited {@link PrimedTnt}
     * that inflicts {@code soulfire:soul_burn} to living entities in its blast radius on detonation.
     */
    public static boolean igniteSoulTnt(ServerLevel level, BlockPos pos, @Nullable LivingEntity igniter) {
        if (!level.getBlockState(pos).is(Blocks.TNT)) return false;

        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 11);
        PrimedTnt tnt = new PrimedTnt(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, igniter);
        SoulBurnData data = tnt.getData(ModAttachments.SOUL_BURN.get());
        data.setSoulTnt(true);
        level.addFreshEntity(tnt);
        syncToTracking(tnt, data, true);

        level.playSound(null, tnt.getX(), tnt.getY(), tnt.getZ(), SoundEvents.TNT_PRIMED, SoundSource.BLOCKS, 1.0F, 1.22F);
        level.playSound(null, tnt.getX(), tnt.getY(), tnt.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.BLOCKS, 0.95F, 1.38F);
        level.gameEvent(igniter, GameEvent.PRIME_FUSE, pos);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, tnt.getX(), tnt.getY() + 0.65, tnt.getZ(),
                12, 0.28, 0.28, 0.28, 0.04);
        level.sendParticles(ParticleTypes.SOUL, tnt.getX(), tnt.getY() + 0.75, tnt.getZ(),
                5, 0.22, 0.22, 0.22, 0.03);
        return true;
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
     * Triggers Soul Burst (魂焰迸裂) on a target afflicted with {@code soulfire:soul_burn}.
     */
    public static boolean triggerSoulBurst(LivingEntity target, @Nullable Entity direct, @Nullable Entity attacker) {
        return triggerSoulBurstWithDamage(target, direct, attacker) >= 0.0F;
    }

    /**
     * Triggers Soul Burst and returns total actual damage dealt (primary target + AoE shockwave splash),
     * or {@code -1.0F} if the target was not eligible for Soul Burst.
     *
     * Formulas (p = soulBurnLevel):
     * - Primary damage: {@code 5.0 + 2.0 * p} (removes Soul Burn on primary target)
     * - AoE shockwave radius: {@code 1.5 + p} (+1.5 on Soul Soil, capped at 24m)
     * - AoE shockwave damage: {@code 1.0 * p} with radial knockback impulse;
     *   neither applies nor clears Soul Burn on hit neighbors!
     * - All damage (primary + AoE shockwave) is summed into the returned total damage dealt.
     */
    public static float triggerSoulBurstWithDamage(LivingEntity target, @Nullable Entity direct, @Nullable Entity attacker) {
        if (!(target.level() instanceof ServerLevel level)) return -1.0F;
        MobEffectInstance burnEffect = target.getEffect(ModMobEffects.SOUL_BURN);
        if (burnEffect == null) return -1.0F;

        SoulBurnData data = target.getData(ModAttachments.SOUL_BURN.get());
        if (data.getBurstCooldown() > 0) {
            return -1.0F;
        }

        int soulBurnLevel = Math.max(1, burnEffect.getAmplifier() + 1);
        float primaryDamage = 5.0F + 2.0F * soulBurnLevel;
        float splashDamage = 1.0F * soulBurnLevel;

        boolean onSoulSoil = isStandingOnSoulSoil(target);
        double radius = Math.min(MAX_BURST_RADIUS, 1.5 + soulBurnLevel + (onSoulSoil ? SOUL_SOIL_BONUS_RADIUS : 0.0));
        boolean superBurst = onSoulSoil || soulBurnLevel >= 3;

        // HARD ANTI-RECURSION INVARIANT: remove Soul Burn effect & set cooldown on primary target BEFORE dealing damage!
        target.removeEffect(ModMobEffects.SOUL_BURN);
        if (isFireImmuneEntity(target)) {
            data.setSoulFireTicks(0);
            data.setReinforced(false);
        }
        data.setBurstCooldown(BURST_COOLDOWN_TICKS);
        syncToTracking(target, data, true);

        double cx = target.getX();
        double cy = target.getY() + target.getBbHeight() * 0.5;
        double cz = target.getZ();

        // Primary Soul Burst damage (bypass recent Soul Fire DoT / sibling shockwave i-frames so burst always lands cleanly)
        if (target.invulnerableTime > 0 && ModDamageTypes.isSoulDamage(target.getLastDamageSource())) {
            target.invulnerableTime = 0;
        }
        float preTotal = target.getHealth() + target.getAbsorptionAmount();
        boolean primaryHurt = target.hurt(ModDamageTypes.soulBurst(level, direct, attacker), primaryDamage);
        float postTotal = target.getHealth() + target.getAbsorptionAmount();
        float totalDamageDealt = primaryHurt ? Math.max(0.0F, preTotal - postTotal) : 0.0F;
        if (target instanceof SoulSovereignEntity boss) {
            boss.onSoulBurstHit(soulBurnLevel, soulBurnLevel >= SoulSovereignEntity.BRITTLENESS_THRESHOLD);
        }

        // Non-destructive radial shockwave AoE within (1.5 + p) blocks:
        // Neither applies Soul Burn nor clears existing Soul Burn on hit neighbors!
        AABB box = target.getBoundingBox().inflate(radius);
        double radiusSqr = radius * radius;
        List<LivingEntity> neighbors = level.getEntitiesOfClass(LivingEntity.class, box, candidate -> {
            if (candidate == target || candidate instanceof com.soulfire.entity.SoulLanternEntity || !candidate.isAlive() || candidate.isSpectator()) return false;
            if (attacker != null && (candidate == attacker || candidate.isAlliedTo(attacker))) return false;
            if (candidate instanceof TamableAnimal pet && attacker != null && attacker.getUUID().equals(pet.getOwnerUUID())) {
                return false;
            }
            return candidate.distanceToSqr(target) <= radiusSqr;
        });

        List<Vec3> arcTargets = new ArrayList<>();
        for (LivingEntity neighbor : neighbors) {
            if (neighbor.invulnerableTime > 0 && ModDamageTypes.isSoulDamage(neighbor.getLastDamageSource())) {
                neighbor.invulnerableTime = 0;
            }
            float nPreTotal = neighbor.getHealth() + neighbor.getAbsorptionAmount();
            boolean nHurt = neighbor.hurt(ModDamageTypes.soulBurst(level, direct, attacker), splashDamage);
            if (nHurt) {
                float nPostTotal = neighbor.getHealth() + neighbor.getAbsorptionAmount();
                totalDamageDealt += Math.max(0.0F, nPreTotal - nPostTotal);
                if (neighbor instanceof SoulSovereignEntity neighborBoss) {
                    neighborBoss.onSoulBurstHit(1, false);
                }

                // Radial small shockwave knockback impulse (does NOT apply or clear Soul Burn!)
                applyShockwaveImpulse(target, neighbor, radius, soulBurnLevel);

                if (arcTargets.size() < 12) {
                    arcTargets.add(new Vec3(neighbor.getX(), neighbor.getY() + neighbor.getBbHeight() * 0.5, neighbor.getZ()));
                }
            }
        }

        // Punchy layered sound signature (shockwave pop + deep bass boom + crystal shatter + soul roar!)
        level.playSound(null, cx, cy, cz, SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.HOSTILE,
                superBurst ? 1.25F : 1.0F, superBurst ? 0.72F : 0.88F);
        level.playSound(null, cx, cy, cz, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE,
                superBurst ? 1.05F : 0.80F, superBurst ? 1.15F : 1.38F);
        level.playSound(null, cx, cy, cz, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE,
                1.1F, superBurst ? 1.25F : 1.48F);
        level.playSound(null, cx, cy, cz, SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE,
                1.4F, superBurst ? 0.85F : 1.05F);
        if (superBurst) {
            level.playSound(null, cx, cy, cz, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 0.55F, 1.55F);
        }

        // Broadcast rich client-side 3D shockwave, vertical pillar, contagion lightning arcs & micro camera shake!
        byte style = superBurst ? SoulBurstVfxPayload.STYLE_SUPER_BURST : SoulBurstVfxPayload.STYLE_BURST;
        PacketDistributor.sendToPlayersNear(level, null, cx, cy, cz, 56.0,
                new SoulBurstVfxPayload(cx, cy, cz, (float) radius, style, arcTargets));

        return totalDamageDealt;
    }

    private static void applyShockwaveImpulse(LivingEntity epicenter, LivingEntity victim, double radius, int soulBurnLevel) {
        double resist = victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        double scale = Math.max(0.0, 1.0 - resist);
        if (scale <= 1e-3) return;

        double dx = victim.getX() - epicenter.getX();
        double dz = victim.getZ() - epicenter.getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        double nx;
        double nz;
        if (dist > 1e-4) {
            nx = dx / dist;
            nz = dz / dist;
        } else {
            double ang = victim.getRandom().nextDouble() * Math.PI * 2.0;
            nx = Math.cos(ang);
            nz = Math.sin(ang);
        }

        double falloff = Mth.clamp(1.0 - (dist / Math.max(1.0, radius)) * 0.55, 0.35, 1.0);
        double horizPush = Mth.clamp(0.28 + 0.055 * soulBurnLevel, 0.30, 0.70) * falloff * scale;
        double vertPush = Mth.clamp(0.11 + 0.015 * soulBurnLevel, 0.12, 0.25) * falloff * scale;

        victim.push(nx * horizPush, vertPush, nz * horizPush);
        victim.hurtMarked = true;
    }

    public static void syncToTracking(Entity entity, SoulBurnData data, boolean force) {
        if (entity.level().isClientSide) return;
        int level = getSoulBurnLevel(entity);
        boolean effReinforced = isReinforced(entity, data);
        if (force || data.needsSync(level, effReinforced)) {
            data.markSynced(level, effReinforced);
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                    entity,
                    new SyncSoulBurnPayload(
                            entity.getId(),
                            data.getSoulFireTicks(),
                            level,
                            data.isSoulArrow(),
                            effReinforced,
                            data.isSoulTnt()
                    )
            );
        }
    }

    public static void syncToPlayer(ServerPlayer player, Entity target) {
        int level = getSoulBurnLevel(target);
        boolean hasData = target.hasData(ModAttachments.SOUL_BURN.get());
        if (level <= 0 && !hasData) return;

        int soulFireTicks = 0;
        boolean soulArrow = false;
        boolean soulTnt = false;
        SoulBurnData data = null;
        if (hasData) {
            data = target.getData(ModAttachments.SOUL_BURN.get());
            soulFireTicks = data.getSoulFireTicks();
            soulArrow = data.isSoulArrow();
            soulTnt = data.isSoulTnt();
        }
        boolean effReinforced = isReinforced(target, data);
        if (soulFireTicks > 0 || level > 0 || soulArrow || soulTnt) {
            PacketDistributor.sendToPlayer(player,
                    new SyncSoulBurnPayload(target.getId(), soulFireTicks, level, soulArrow, effReinforced, soulTnt));
        }
    }

    private SoulBurnHelper() {}
}
