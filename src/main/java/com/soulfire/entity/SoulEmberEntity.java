package com.soulfire.entity;

import com.soulfire.block.SoulAnchorBlock;
import com.soulfire.block.SoulAnchorBlockEntity;
import com.soulfire.block.SoulBrazierBlock;
import com.soulfire.block.SoulBrazierBlockEntity;
import com.soulfire.item.SoulLanternItem;
import com.soulfire.registry.ModBlocks;
import com.soulfire.registry.ModEnchantments;
import com.soulfire.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Soul Ember (余魂微粒): floating cyan spirit orb spawned when a Soul Burning mob or Boss minion dies.
 * Automatically homes toward the nearest chargeable Soul Lantern (held or deployed), Soul Anchor, or lit Soul Brazier,
 * and gracefully fades out after 8 seconds if unabsorbed (with +3s flight grace when actively homing).
 */
public class SoulEmberEntity extends Entity {
    public static final int MAX_LIFETIME = 160;        // 8 seconds idle before dissipating
    public static final int MAX_HOMING_LIFETIME = 220; // Up to 11 seconds while actively homing to a long-range target
    public static final int FADE_DURATION = 40;        // Final 2 seconds visibly fade, shrink & rise

    private static final EntityDataAccessor<Integer> DATA_SYNCED_AGE =
            SynchedEntityData.defineId(SoulEmberEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_HOMING =
            SynchedEntityData.defineId(SoulEmberEntity.class, EntityDataSerializers.BOOLEAN);

    private int age = 0;

    // Server-side cached target state (re-scanned periodically to avoid heavy per-tick AABB/block sweeps)
    @Nullable
    private UUID cachedLanternId;
    @Nullable
    private UUID cachedPlayerId;
    @Nullable
    private BlockPos cachedSinkPos;
    private int cachedSiphonLvl = 0;

    public SoulEmberEntity(EntityType<? extends SoulEmberEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public SoulEmberEntity(Level level, double x, double y, double z) {
        this(ModEntities.SOUL_EMBER.get(), level);
        this.setPos(x, y, z);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_SYNCED_AGE, 0);
        builder.define(DATA_HOMING, false);
    }

    /** Returns 1.0 during full life (or while actively homing), then smoothly fades 1.0 -> 0.0 during the final 2s idle. */
    public float getFadeAlpha(float partialTicks) {
        int limit = this.entityData.get(DATA_HOMING) ? MAX_HOMING_LIFETIME : MAX_LIFETIME;
        float effectiveAge = this.age + partialTicks;
        float fadeStart = limit - FADE_DURATION;
        if (effectiveAge <= fadeStart) return 1.0F;
        return Mth.clamp(1.0F - (effectiveAge - fadeStart) / (float) FADE_DURATION, 0.0F, 1.0F);
    }

    @Override
    public void tick() {
        super.tick();
        age++;

        if (level().isClientSide) {
            int synced = this.entityData.get(DATA_SYNCED_AGE);
            if (Math.abs(synced - age) > 12) {
                age = synced;
            }
            float fade = getFadeAlpha(0.0F);
            if (fade > 0.35F && age % 2 == 0) {
                level().addParticle(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 0.1, getZ(), 0, 0.01, 0);
            } else if (fade <= 0.35F && age % 6 == 0) {
                level().addParticle(ParticleTypes.SOUL, getX(), getY() + 0.1, getZ(), 0, 0.025, 0);
            }
            move(MoverType.SELF, getDeltaMovement());
            return;
        }

        if (!(level() instanceof ServerLevel sl)) return;

        // Refresh lantern / player target every 5 ticks (or immediately when targetless on first tick)
        if (age == 1 || age % 5 == 0) {
            refreshLanternTargets(sl);
        }

        // Priority 1a: Active deployed Soul Lantern
        SoulLanternEntity deployedLantern = resolveCachedDeployedLantern(sl);
        if (deployedLantern != null) {
            setHomingState(true);
            int siphonLvl = deployedLantern.getSiphonLevel();
            Vec3 targetPos = new Vec3(deployedLantern.getX(), deployedLantern.getY() + 0.45, deployedLantern.getZ());
            steerToward(targetPos, 0.38 + 0.08 * siphonLvl);
            if (position().distanceToSqr(targetPos) < 1.0) {
                int gain = 1 + siphonLvl;
                if (deployedLantern.absorbSoulEmber(sl, gain)) {
                    sl.playSound(null, deployedLantern.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.NEUTRAL, 0.65F, 1.55F + siphonLvl * 0.1F);
                    sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, targetPos.x, targetPos.y, targetPos.z, 6 + siphonLvl * 3, 0.15, 0.15, 0.15, 0.03);
                    discard();
                    return;
                }
            }
            finishServerTick(sl, true);
            return;
        }

        // Priority 1b: Player holding a chargeable Soul Lantern
        ServerPlayer lanternHolder = resolveCachedLanternHolder(sl);
        if (lanternHolder != null) {
            ItemStack lantern = getChargeableLantern(lanternHolder);
            if (!lantern.isEmpty()) {
                setHomingState(true);
                int siphonLvl = cachedSiphonLvl;
                Vec3 targetPos = lanternHolder.getEyePosition().subtract(0, 0.35, 0);
                steerToward(targetPos, 0.38 + 0.08 * siphonLvl);
                if (position().distanceToSqr(targetPos) < 1.25) {
                    int gain = 1 + siphonLvl;
                    if (SoulLanternItem.addCharges(lantern, gain)) {
                        sl.playSound(null, lanternHolder.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 0.65F, 1.5F + siphonLvl * 0.1F);
                        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY(), getZ(), 6 + siphonLvl * 3, 0.1, 0.1, 0.1, 0.03);
                        discard();
                        return;
                    }
                }
                finishServerTick(sl, true);
                return;
            }
            cachedPlayerId = null;
        }

        // Priority 2: Cached SoulAnchor (charges < 4) or lit SoulBrazier within 12m (re-scanned every 10t via chunk BlockEntities!)
        if (cachedSinkPos == null ? (age == 1 || age % 10 == 0) : (age % 10 == 0 || !isValidSinkBlock(sl, cachedSinkPos))) {
            cachedSinkPos = findSinkBlock(sl);
        }

        if (cachedSinkPos != null && isValidSinkBlock(sl, cachedSinkPos)) {
            setHomingState(true);
            Vec3 center = Vec3.atCenterOf(cachedSinkPos).add(0, 0.35, 0);
            steerToward(center, 0.30);
            if (position().distanceToSqr(center) < 0.85) {
                BlockEntity be = sl.getBlockEntity(cachedSinkPos);
                if (be instanceof SoulAnchorBlockEntity anchorBe && anchorBe.absorbSoulEmber()) {
                    sl.playSound(null, cachedSinkPos, SoundEvents.SOUL_ESCAPE.value(), SoundSource.BLOCKS, 0.7F, 1.4F);
                    sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, center.x, center.y, center.z, 8, 0.15, 0.15, 0.15, 0.03);
                    discard();
                    return;
                }
                if (be instanceof SoulBrazierBlockEntity brazierBe && brazierBe.absorbSoulEmber()) {
                    sl.playSound(null, cachedSinkPos, SoundEvents.SOUL_ESCAPE.value(), SoundSource.BLOCKS, 0.7F, 1.4F);
                    sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, center.x, center.y, center.z, 8, 0.15, 0.15, 0.15, 0.03);
                    discard();
                    return;
                }
            }
            finishServerTick(sl, true);
            return;
        }

        // Idle hover (drifts gently upward during final 2s fade-out)
        setHomingState(false);
        double rise = age > (MAX_LIFETIME - FADE_DURATION) ? 0.012 : 0.0;
        double bob = Math.sin(age * 0.15) * 0.015;
        setDeltaMovement(getDeltaMovement().scale(0.92).add(0, bob + rise, 0));
        finishServerTick(sl, false);
    }

    private void setHomingState(boolean homing) {
        if (this.entityData.get(DATA_HOMING) != homing) {
            this.entityData.set(DATA_HOMING, homing);
        }
    }

    private void finishServerTick(ServerLevel sl, boolean homing) {
        int limit = homing ? MAX_HOMING_LIFETIME : MAX_LIFETIME;
        if (age % 10 == 0 || age == MAX_LIFETIME - FADE_DURATION) {
            this.entityData.set(DATA_SYNCED_AGE, age);
        }
        if (age >= limit) {
            sl.sendParticles(ParticleTypes.SOUL, getX(), getY() + 0.15, getZ(), 4, 0.12, 0.12, 0.12, 0.025);
            discard();
            return;
        }
        move(MoverType.SELF, getDeltaMovement());
    }

    private void steerToward(Vec3 target, double speed) {
        Vec3 dir = target.subtract(position());
        double len = dir.length();
        if (len > 1e-4) {
            Vec3 desired = dir.scale(speed / len);
            setDeltaMovement(getDeltaMovement().lerp(desired, 0.28));
        }
    }

    private void refreshLanternTargets(ServerLevel sl) {
        SoulLanternEntity bestLantern = null;
        double bestLanternDist = Double.MAX_VALUE;
        for (SoulLanternEntity l : SoulLanternEntity.getActiveLanterns(sl)) {
            if (!l.canAbsorbEmber() || l.level() != sl) continue;
            double range = 16.0 + 6.0 * l.getSiphonLevel();
            double d = l.distanceToSqr(this);
            if (d <= range * range && d < bestLanternDist) {
                bestLanternDist = d;
                bestLantern = l;
            }
        }

        ServerPlayer bestPlayer = null;
        double bestPlayerDist = Double.MAX_VALUE;
        int bestPlayerSiphon = 0;
        for (ServerPlayer p : sl.players()) {
            if (!p.isAlive() || p.isSpectator()) continue;
            // Quick coarse distance pre-check before inspecting inventory & enchantments
            double d = p.distanceToSqr(this);
            if (d > 28.0 * 28.0 || d >= bestPlayerDist) continue;
            ItemStack lantern = getChargeableLantern(p);
            if (lantern.isEmpty()) continue;
            int siphonLvl = ModEnchantments.getLevel(sl, lantern, ModEnchantments.SOUL_SIPHON);
            double range = 16.0 + 6.0 * siphonLvl;
            if (d <= range * range) {
                bestPlayerDist = d;
                bestPlayer = p;
                bestPlayerSiphon = siphonLvl;
            }
        }

        if (bestLantern != null && (bestPlayer == null || bestLanternDist < bestPlayerDist)) {
            cachedLanternId = bestLantern.getUUID();
            cachedPlayerId = null;
            cachedSiphonLvl = bestLantern.getSiphonLevel();
        } else if (bestPlayer != null) {
            cachedLanternId = null;
            cachedPlayerId = bestPlayer.getUUID();
            cachedSiphonLvl = bestPlayerSiphon;
        } else {
            cachedLanternId = null;
            cachedPlayerId = null;
            cachedSiphonLvl = 0;
        }
    }

    @Nullable
    private SoulLanternEntity resolveCachedDeployedLantern(ServerLevel sl) {
        if (cachedLanternId == null) return null;
        Entity e = sl.getEntity(cachedLanternId);
        if (e instanceof SoulLanternEntity lantern && lantern.canAbsorbEmber()) {
            double range = 16.0 + 6.0 * lantern.getSiphonLevel() + 2.0;
            if (lantern.distanceToSqr(this) <= range * range) {
                return lantern;
            }
        }
        cachedLanternId = null;
        return null;
    }

    @Nullable
    private ServerPlayer resolveCachedLanternHolder(ServerLevel sl) {
        if (cachedPlayerId == null) return null;
        ServerPlayer p = sl.getServer().getPlayerList().getPlayer(cachedPlayerId);
        if (p != null && p.level() == sl && p.isAlive() && !p.isSpectator()) {
            double range = 16.0 + 6.0 * cachedSiphonLvl + 2.0;
            if (p.distanceToSqr(this) <= range * range) {
                return p;
            }
        }
        cachedPlayerId = null;
        return null;
    }

    private static ItemStack getChargeableLantern(Player player) {
        ItemStack main = player.getMainHandItem();
        if (SoulLanternItem.isLantern(main)
                && !SoulLanternItem.isInfinite(main)
                && !SoulLanternItem.isDeployed(main)
                && SoulLanternItem.getCharges(main) < SoulLanternItem.MAX_CHARGES) {
            return main;
        }
        ItemStack off = player.getOffhandItem();
        if (SoulLanternItem.isLantern(off)
                && !SoulLanternItem.isInfinite(off)
                && !SoulLanternItem.isDeployed(off)
                && SoulLanternItem.getCharges(off) < SoulLanternItem.MAX_CHARGES) {
            return off;
        }
        return ItemStack.EMPTY;
    }

    private static boolean isValidSinkBlock(ServerLevel sl, BlockPos pos) {
        if (!sl.isLoaded(pos)) return false;
        BlockState st = sl.getBlockState(pos);
        if (st.is(ModBlocks.SOUL_ANCHOR.get()) && st.getValue(SoulAnchorBlock.CHARGES) < 4) {
            return true;
        }
        return st.is(ModBlocks.SOUL_BRAZIER.get())
                && st.getValue(SoulBrazierBlock.LIT)
                && sl.getBlockEntity(pos) instanceof SoulBrazierBlockEntity be
                && be.canAbsorbEmber();
    }

    /**
     * Fast chunk BlockEntity lookup for Soul Anchors and lit Soul Braziers within 12m horizontally / 5m vertically,
     * avoiding scanning 6,875 individual block states.
     */
    @Nullable
    private BlockPos findSinkBlock(ServerLevel sl) {
        BlockPos origin = blockPosition();
        int minCx = (origin.getX() - 12) >> 4;
        int maxCx = (origin.getX() + 12) >> 4;
        int minCz = (origin.getZ() - 12) >> 4;
        int maxCz = (origin.getZ() + 12) >> 4;

        BlockPos best = null;
        double bestDist = 12.0 * 12.0;
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                LevelChunk chunk = sl.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (!(be instanceof SoulAnchorBlockEntity) && !(be instanceof SoulBrazierBlockEntity)) {
                        continue;
                    }
                    BlockPos pos = be.getBlockPos();
                    if (Math.abs(pos.getY() - origin.getY()) > 6) continue;
                    double d = pos.distSqr(origin);
                    if (d >= bestDist) continue;
                    if (isValidSinkBlock(sl, pos)) {
                        bestDist = d;
                        best = pos.immutable();
                    }
                }
            }
        }
        return best;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        age = tag.getInt("Age");
        this.entityData.set(DATA_SYNCED_AGE, age);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Age", age);
    }
}
