package com.soulfire.entity;

import com.soulfire.item.SoulLanternItem;
import com.soulfire.item.SoulStaffItem;
import com.soulfire.network.SoulBurstVfxPayload;
import com.soulfire.registry.ModDamageTypes;
import com.soulfire.registry.ModEntities;
import com.soulfire.soul.SoulBurnHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Deployed Soul-Catching Lantern Entity (实体态集魂提灯):
 * - Linked to the disabled Soul Lantern ItemStack remaining in the player's inventory.
 * - Continuously syncs remaining charges live into the linked inventory stack (and mirrored Soul Staff bar!).
 * - Every 1 second (20t), fires up to 3 comets within 32 blocks (2 stored charges per shot;
 *   if 1 residual ember remains, uses it for 1 final shot so odd charges never get stranded):
 *     * Applies ONLY the {@code soulfire:soul_burn} status effect to mobs (NEVER Soul Fire flames!).
 *     * Per-shot target priority (highest -> lowest, scaled by current {@code stacksPerShot = 1 + Soul Intensify}):
 *       0 applications (unburned) -> 1 application -> unprimed TNT -> 2 applications -> 3+ applications (ascending).
 * - With {@code soulfire:soul_lure} (诱魂 I), acts as a living aggro decoy that draws nearby hostile mobs
 *   within 24 blocks to prioritize targeting the lantern; hostile hits drain Soul Charges instead of instant recall.
 * - When depleted, punched by a player to recall, or if owner moves >96m / changes dimension, dissipates cleanly
 *   with NO item drop and unlocks the player's inventory lantern with exact remaining charges!
 */
public class SoulLanternEntity extends LivingEntity {
    public static final double RANGE = 32.0;
    public static final double LURE_RANGE = 24.0;
    public static final int LURE_INTERVAL_TICKS = 10;
    public static final double MAX_OWNER_DISTANCE = 96.0;
    public static final int VOLLEY_INTERVAL_TICKS = 20; // 1 second
    public static final int FIRST_VOLLEY_DELAY = 10;    // 0.5s after placement
    public static final int SHOTS_PER_VOLLEY = 3;
    public static final int COST_PER_SHOT = 2;
    public static final int SOUL_BURN_DURATION = 120;

    public static final int MAX_NOVA_LEVEL = 3;

    /** Lightweight per-dimension index of live deployed lanterns so SoulEmberEntity and Soul Lure avoid wide scans. */
    private static final Map<ResourceKey<Level>, Set<SoulLanternEntity>> ACTIVE_BY_DIM = new ConcurrentHashMap<>();

    private static final EntityDataAccessor<Integer> DATA_CHARGES =
            SynchedEntityData.defineId(SoulLanternEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FIRE_PULSE =
            SynchedEntityData.defineId(SoulLanternEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_INFINITE =
            SynchedEntityData.defineId(SoulLanternEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_LURE =
            SynchedEntityData.defineId(SoulLanternEntity.class, EntityDataSerializers.BOOLEAN);

    @Nullable
    private UUID ownerUuid;
    private int fireTicker = 0;
    private int depleteDelay = -1;
    private int mobHitCooldown = 0;
    private boolean finished = false;
    private int lanternNovaEnchantLevel = 0;
    private int novaLevel = 0;
    private boolean novaRefilled = false;
    private int siphonLevel = 0;

    public SoulLanternEntity(EntityType<? extends SoulLanternEntity> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
        this.setHealth(this.getMaxHealth());
    }

    public SoulLanternEntity(Level level, double x, double y, double z, int charges, @Nullable UUID ownerUuid) {
        this(ModEntities.SOUL_LANTERN.get(), level);
        this.setPos(x, y, z);
        this.setCharges(charges);
        this.ownerUuid = ownerUuid;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return LivingEntity.createLivingAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    public static Collection<SoulLanternEntity> getActiveLanterns(ServerLevel sl) {
        Set<SoulLanternEntity> set = ACTIVE_BY_DIM.get(sl.dimension());
        return set != null ? set : Collections.emptyList();
    }

    public static void clearActiveRegistry() {
        ACTIVE_BY_DIM.clear();
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        if (!level().isClientSide) {
            ACTIVE_BY_DIM.computeIfAbsent(level().dimension(), k -> ConcurrentHashMap.newKeySet()).add(this);
        }
    }

    @Override
    public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        if (!level().isClientSide) {
            Set<SoulLanternEntity> set = ACTIVE_BY_DIM.get(level().dimension());
            if (set != null) {
                set.remove(this);
            }
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_CHARGES, SoulLanternItem.MAX_CHARGES);
        builder.define(DATA_FIRE_PULSE, 0);
        builder.define(DATA_INFINITE, false);
        builder.define(DATA_LURE, false);
    }

    public boolean isInfinite() {
        return this.entityData.get(DATA_INFINITE);
    }

    public void setInfinite(boolean infinite) {
        this.entityData.set(DATA_INFINITE, infinite);
        if (infinite) {
            this.entityData.set(DATA_CHARGES, SoulLanternItem.MAX_CHARGES);
            this.depleteDelay = -1;
        }
    }

    public boolean hasSoulLure() {
        return this.entityData.get(DATA_LURE);
    }

    public void setSoulLure(boolean lure) {
        this.entityData.set(DATA_LURE, lure);
    }

    public int getLanternNovaEnchantLevel() {
        return lanternNovaEnchantLevel;
    }

    public void setLanternNovaEnchantLevel(int level) {
        this.lanternNovaEnchantLevel = level > 0 ? Mth.clamp(level, 1, MAX_NOVA_LEVEL) : 0;
    }

    public static boolean isLureEligible(Mob mob) {
        if (!mob.isAlive() || mob.isSpectator()) return false;
        if (!(mob instanceof Enemy)) return false;
        if (mob instanceof SoulSovereignEntity
                || mob instanceof DarkSoulCoreEntity
                || mob instanceof SovereignLanternEntity
                || mob instanceof EnderDragon) {
            return false;
        }
        return true;
    }

    public boolean canLureMob(Mob mob) {
        if (!this.isAlive() || this.finished || !this.hasSoulLure()) return false;
        if (!isLureEligible(mob)) return false;
        if (ownerUuid != null) {
            if (mob instanceof TamableAnimal pet && ownerUuid.equals(pet.getOwnerUUID())) {
                return false;
            }
            if (level() instanceof ServerLevel sl) {
                Entity owner = sl.getEntity(ownerUuid);
                if (owner != null && mob.isAlliedTo(owner)) {
                    return false;
                }
            }
        }
        return mob.distanceToSqr(this) <= LURE_RANGE * LURE_RANGE;
    }

    @Nullable
    public static SoulLanternEntity findNearestLureLantern(ServerLevel sl, Mob mob) {
        if (!isLureEligible(mob)) return null;
        Collection<SoulLanternEntity> lanterns = getActiveLanterns(sl);
        if (lanterns.isEmpty()) return null;
        SoulLanternEntity best = null;
        double bestDistSqr = LURE_RANGE * LURE_RANGE;
        for (SoulLanternEntity lantern : lanterns) {
            if (!lantern.hasSoulLure() || !lantern.canLureMob(mob)) continue;
            double d = mob.distanceToSqr(lantern);
            if (d <= bestDistSqr) {
                bestDistSqr = d;
                best = lantern;
            }
        }
        return best;
    }

    /**
     * Redirects both Goal-based and Brain-based hostile mobs to prioritize attacking {@code lantern}.
     * Returns true if the mob's target actually changed so fresh lure wisps can be emitted cleanly.
     */
    public static boolean redirectMobToLantern(Mob mob, SoulLanternEntity lantern) {
        boolean changed = mob.getTarget() != lantern;
        if (changed) {
            mob.setTarget(lantern);
        }
        if (mob instanceof NeutralMob neutral) {
            if (!lantern.getUUID().equals(neutral.getPersistentAngerTarget())) {
                neutral.setPersistentAngerTarget(lantern.getUUID());
                changed = true;
            }
            if (neutral.getRemainingPersistentAngerTime() < 120) {
                neutral.setRemainingPersistentAngerTime(200);
            }
        }
        Brain<?> brain = mob.getBrain();
        if (brain.checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)) {
            if (brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) != lantern) {
                changed = true;
            }
            brain.setMemory(MemoryModuleType.ATTACK_TARGET, lantern);
            if (brain.checkMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE, MemoryStatus.REGISTERED)) {
                brain.eraseMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE);
            }
        }
        if (brain.checkMemory(MemoryModuleType.ANGRY_AT, MemoryStatus.REGISTERED)) {
            brain.setMemoryWithExpiry(MemoryModuleType.ANGRY_AT, lantern.getUUID(), 120L);
        }
        return changed;
    }

    private void lureNearbyHostiles(ServerLevel sl) {
        if (!hasSoulLure() || finished || !isAlive()) return;
        AABB box = getBoundingBox().inflate(LURE_RANGE);
        List<Mob> mobs = sl.getEntitiesOfClass(Mob.class, box, this::canLureMob);
        for (Mob mob : mobs) {
            if (findNearestLureLantern(sl, mob) != this) continue;
            if (redirectMobToLantern(mob, this)) {
                sl.sendParticles(ParticleTypes.SOUL,
                        mob.getX(), mob.getY() + mob.getBbHeight() + 0.35, mob.getZ(),
                        3, 0.2, 0.12, 0.2, 0.02);
            }
        }
    }

    public int getCharges() {
        return isInfinite() ? SoulLanternItem.MAX_CHARGES : this.entityData.get(DATA_CHARGES);
    }

    public void setCharges(int charges) {
        int val = isInfinite() ? SoulLanternItem.MAX_CHARGES : Math.max(0, Math.min(SoulLanternItem.MAX_CHARGES, charges));
        this.entityData.set(DATA_CHARGES, val);
    }

    public int getFirePulse() {
        return this.entityData.get(DATA_FIRE_PULSE);
    }

    public boolean isFinished() {
        return finished;
    }

    @Nullable
    public UUID getOwnerUuid() {
        return ownerUuid;
    }

    public int getSiphonLevel() {
        return siphonLevel;
    }

    public void setSiphonLevel(int level) {
        this.siphonLevel = Math.max(0, level);
    }

    public boolean canAbsorbEmber() {
        return this.isAlive() && !this.finished && !isInfinite() && getCharges() < SoulLanternItem.MAX_CHARGES;
    }

    /**
     * Directly absorbs incoming Soul Embers while deployed, immediately updating the 3D lantern,
     * cancelling pending depletion if rescued in time, and live-syncing to the linked inventory stack & Soul Staff bar.
     */
    public boolean absorbSoulEmber(ServerLevel sl, int gain) {
        if (!canAbsorbEmber() || gain <= 0) return false;
        int cur = getCharges();
        int next = Math.min(SoulLanternItem.MAX_CHARGES, cur + gain);
        if (next <= cur) return false;
        setCharges(next);
        this.depleteDelay = -1;
        this.entityData.set(DATA_FIRE_PULSE, Math.max(getFirePulse(), 5));
        syncLinkedItem(sl, next, true);
        return true;
    }

    /**
     * Triggered by the Soul Staff's {@code soulfire:lantern_nova} enchantment (levels 1..3) when the player casts Soul Burst:
     * unleashes a non-destructive explosion matching vanilla TNT radius (4.0F -> 8.0m) with damage scaled to
     * {@code 0.3 * level} of vanilla TNT damage (0.3x / 0.6x / 0.9x), ignites nearby TNT blocks as non-destructive Soul TNT,
     * refills this lantern to full capacity (32/32) AT MOST ONCE per deployed instance, marks this lantern to detonate once
     * more at the same level when it naturally expires, and returns total actual HP/absorption damage dealt so it counts
     * toward Soul Burst damage & cooldown reduction.
     */
    public float triggerNovaExplosion(ServerLevel sl, Player caster, int level) {
        if (finished || !this.isAlive()) return 0.0F;

        int clampedLevel = Mth.clamp(level, 1, MAX_NOVA_LEVEL);
        this.novaLevel = Math.max(this.novaLevel, clampedLevel);

        // Each deployed lantern instance may only refill its Soul Embers once (do not waste it if already at 32/32 or infinite)
        boolean didRefill = false;
        if (!isInfinite() && !this.novaRefilled && (getCharges() < SoulLanternItem.MAX_CHARGES || this.depleteDelay >= 0)) {
            this.novaRefilled = true;
            didRefill = true;
            setCharges(SoulLanternItem.MAX_CHARGES);
            this.depleteDelay = -1;
            syncLinkedItem(sl, SoulLanternItem.MAX_CHARGES, true);
        }
        this.entityData.set(DATA_FIRE_PULSE, 12);

        return detonateNonDestructiveTntBlast(sl, caster, clampedLevel, didRefill);
    }

    /**
     * Unleashes a non-destructive blue-flame explosion matching vanilla TNT radius (4.0F -> 8.0m entity range and exact
     * {@code ExplosionDamageCalculator} knockback, with damage scaled to {@code 0.3 * novaLevel} of vanilla TNT damage),
     * converts TNT blocks in range into non-destructive Soul TNT, and returns total actual HP/absorption damage dealt.
     */
    private float detonateNonDestructiveTntBlast(ServerLevel sl, @Nullable LivingEntity caster,
                                                 int explosionLevel, boolean withRefillChime) {
        final float tntRadius = 4.0F;
        final double blastDiameter = tntRadius * 2.0D; // Vanilla TNT entity blast radius = 8.0 blocks
        final double blastDiameterSqr = blastDiameter * blastDiameter;
        final float damageMultiplier = 0.3F * Mth.clamp(explosionLevel, 1, MAX_NOVA_LEVEL);
        Vec3 center = new Vec3(getX(), getY() + 0.45, getZ());
        UUID protectedOwner = caster != null ? caster.getUUID() : this.ownerUuid;

        sl.gameEvent(this, GameEvent.EXPLODE, center);

        AABB blastBox = new AABB(center, center).inflate(blastDiameter + 1.0);
        List<LivingEntity> victims = sl.getEntitiesOfClass(LivingEntity.class, blastBox, candidate -> {
            if (candidate instanceof SoulLanternEntity) return false;
            if (!candidate.isAlive() || candidate.isSpectator()) return false;
            if (caster != null && (candidate == caster || candidate.isAlliedTo(caster))) return false;
            if (protectedOwner != null && protectedOwner.equals(candidate.getUUID())) return false;
            if (candidate instanceof TamableAnimal pet && protectedOwner != null && protectedOwner.equals(pet.getOwnerUUID())) {
                return false;
            }
            return candidate.distanceToSqr(center) <= blastDiameterSqr;
        });

        float totalDamageDealt = 0.0F;
        List<Vec3> arcTargets = new ArrayList<>();
        DamageSource dmgSource = ModDamageTypes.soulBurst(sl, this, caster);

        for (LivingEntity victim : victims) {
            double dist = Math.sqrt(victim.distanceToSqr(center));
            double normDist = dist / blastDiameter;
            if (normDist > 1.0D) continue;

            float seen = Explosion.getSeenPercent(center, victim);
            double impact = (1.0D - normDist) * (double) seen;
            if (impact <= 0.0D) continue;

            // Vanilla ExplosionDamageCalculator.getEntityDamageAmount for TNT (radius 4.0F, diameter 8.0F), scaled by 0.3 * p
            float tntDamage = (float) ((impact * impact + impact) / 2.0D * 7.0D * blastDiameter + 1.0D);
            float rawDamage = tntDamage * damageMultiplier;

            // Allow Lantern Nova to land right after same-tick Soul Burst damage on the same target
            if (victim.invulnerableTime > 0 && ModDamageTypes.isSoulDamage(victim.getLastDamageSource())) {
                victim.invulnerableTime = 0;
            }

            float preTotal = victim.getHealth() + victim.getAbsorptionAmount();
            boolean hurt = victim.hurt(dmgSource, rawDamage);
            if (hurt) {
                float postTotal = victim.getHealth() + victim.getAbsorptionAmount();
                totalDamageDealt += Math.max(0.0F, preTotal - postTotal);
                if (victim instanceof SoulSovereignEntity boss) {
                    boss.onSoulBurstHit(SoulSovereignEntity.BRITTLENESS_THRESHOLD, true);
                }
                if (arcTargets.size() < 16) {
                    arcTargets.add(new Vec3(victim.getX(), victim.getY() + victim.getBbHeight() * 0.5, victim.getZ()));
                }

                // Vanilla TNT radial knockback scaled by EXPLOSION_KNOCKBACK_RESISTANCE (only when target actually took damage)
                double dx = victim.getX() - center.x;
                double dy = victim.getEyeY() - center.y;
                double dz = victim.getZ() - center.z;
                double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
                double kb = impact * (1.0D - victim.getAttributeValue(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE));
                if (kb > 0.0D) {
                    if (len > 1.0e-4) {
                        victim.setDeltaMovement(victim.getDeltaMovement().add((dx / len) * kb, (dy / len) * kb, (dz / len) * kb));
                    } else {
                        victim.setDeltaMovement(victim.getDeltaMovement().add(0.0D, kb * 0.5D, 0.0D));
                    }
                    victim.hurtMarked = true;
                }
            }
        }

        // Ignite unprimed TNT blocks within the blast sphere into non-destructive Soul TNT
        igniteTntInSphere(sl, center, blastDiameter, caster, arcTargets);

        // Non-destructive TNT blast acoustics + optional refill resonance chime + blue Soul explosion visuals
        float pitch = (1.0F + (sl.random.nextFloat() - sl.random.nextFloat()) * 0.2F) * 0.7F;
        sl.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 4.0F, pitch);
        sl.playSound(null, center.x, center.y, center.z, SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.BLOCKS, 1.4F, 0.72F);
        sl.playSound(null, center.x, center.y, center.z, SoundEvents.SOUL_ESCAPE.value(), SoundSource.BLOCKS, 1.6F, 0.9F);
        if (withRefillChime) {
            sl.playSound(null, center.x, center.y, center.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.3F, 1.5F);
        }

        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z, 1, 0.0, 0.0, 0.0, 0.0);
        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, center.x, center.y, center.z, 40, 1.4, 0.9, 1.4, 0.14);
        sl.sendParticles(ParticleTypes.SOUL, center.x, center.y + 0.2, center.z, 20, 0.8, 0.7, 0.8, 0.08);

        PacketDistributor.sendToPlayersNear(sl, null, center.x, center.y, center.z, 64.0,
                new SoulBurstVfxPayload(center.x, center.y, center.z, (float) blastDiameter,
                        SoulBurstVfxPayload.STYLE_SUPER_BURST, arcTargets));

        return totalDamageDealt;
    }

    /** Palette-filtered search converting every unprimed {@link Blocks#TNT} inside the blast sphere into Soul TNT. */
    private static void igniteTntInSphere(ServerLevel sl, Vec3 center, double radius,
                                          @Nullable LivingEntity igniter, List<Vec3> arcTargets) {
        int minX = (int) Math.floor(center.x - radius);
        int maxX = (int) Math.floor(center.x + radius);
        int minY = Math.max(sl.getMinBuildHeight(), (int) Math.floor(center.y - radius));
        int maxY = Math.min(sl.getMaxBuildHeight() - 1, (int) Math.floor(center.y + radius));
        int minZ = (int) Math.floor(center.z - radius);
        int maxZ = (int) Math.floor(center.z + radius);

        int minCx = minX >> 4;
        int maxCx = maxX >> 4;
        int minCz = minZ >> 4;
        int maxCz = maxZ >> 4;
        int minSec = sl.getSectionIndex(minY);
        int maxSec = sl.getSectionIndex(maxY);
        double radiusSqr = radius * radius;

        List<BlockPos> toIgnite = new ArrayList<>();
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                LevelChunk chunk = sl.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                LevelChunkSection[] sections = chunk.getSections();
                int x0 = Math.max(minX, cx << 4);
                int x1 = Math.min(maxX, (cx << 4) + 15);
                int z0 = Math.max(minZ, cz << 4);
                int z1 = Math.min(maxZ, (cz << 4) + 15);
                for (int secIdx = minSec; secIdx <= maxSec; secIdx++) {
                    if (secIdx < 0 || secIdx >= sections.length) continue;
                    LevelChunkSection section = sections[secIdx];
                    if (section == null || section.hasOnlyAir() || !section.maybeHas(s -> s.is(Blocks.TNT))) {
                        continue;
                    }
                    int secBaseY = sl.getSectionYFromSectionIndex(secIdx) << 4;
                    int y0 = Math.max(minY, secBaseY);
                    int y1 = Math.min(maxY, secBaseY + 15);
                    for (int y = y0; y <= y1; y++) {
                        int ly = y & 15;
                        double dy = (y + 0.5) - center.y;
                        double dy2 = dy * dy;
                        if (dy2 > radiusSqr) continue;
                        for (int z = z0; z <= z1; z++) {
                            int lz = z & 15;
                            double dz = (z + 0.5) - center.z;
                            double dyz2 = dy2 + dz * dz;
                            if (dyz2 > radiusSqr) continue;
                            for (int x = x0; x <= x1; x++) {
                                double dx = (x + 0.5) - center.x;
                                if (dyz2 + dx * dx <= radiusSqr && section.getBlockState(x & 15, ly, lz).is(Blocks.TNT)) {
                                    toIgnite.add(new BlockPos(x, y, z));
                                }
                            }
                        }
                    }
                }
            }
        }

        for (BlockPos pos : toIgnite) {
            if (SoulBurnHelper.igniteSoulTnt(sl, pos, igniter) && arcTargets.size() < 16) {
                arcTargets.add(Vec3.atCenterOf(pos));
            }
        }
    }

    @Override
    public Iterable<ItemStack> getArmorSlots() {
        return Collections.emptyList();
    }

    @Override
    public ItemStack getItemBySlot(EquipmentSlot slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public void setItemSlot(EquipmentSlot slot, ItemStack stack) {}

    @Override
    public HumanoidArm getMainArm() {
        return HumanoidArm.RIGHT;
    }

    @Override
    public boolean canUseSlot(EquipmentSlot slot) {
        return false;
    }

    @Override
    public boolean canTakeItem(ItemStack stack) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {}

    @Override
    protected void pushEntities() {}

    @Override
    public void knockback(double strength, double x, double z) {}

    @Override
    public void travel(Vec3 travelVector) {
        this.setDeltaMovement(Vec3.ZERO);
    }

    @Override
    public void aiStep() {
        this.setDeltaMovement(Vec3.ZERO);
        if (!this.level().isClientSide && this.getHealth() < this.getMaxHealth()) {
            this.setHealth(this.getMaxHealth());
        }
    }

    @Override
    public boolean isAffectedByPotions() {
        return false;
    }

    @Override
    public boolean addEffect(MobEffectInstance effect, @Nullable Entity source) {
        return false;
    }

    @Override
    public void forceAddEffect(MobEffectInstance effect, @Nullable Entity source) {}

    @Override
    public boolean isInWall() {
        return false;
    }

    @Override
    protected int decreaseAirSupply(int currentAir) {
        return currentAir;
    }

    @Override
    public boolean shouldDropExperience() {
        return false;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    @Override
    public boolean isSteppingCarefully() {
        return true;
    }

    @Override
    public boolean canBeSeenAsEnemy() {
        return this.isAlive() && !this.finished && this.hasSoulLure();
    }

    @Nullable
    @Override
    protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource source) {
        return null;
    }

    @Nullable
    @Override
    protected net.minecraft.sounds.SoundEvent getDeathSound() {
        return null;
    }

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide && level() instanceof ServerLevel sl) {
            finishDeployment(sl, false);
        }
    }

    @Override
    public float getPickRadius() {
        return 0.15F;
    }

    @Override
    public void tick() {
        super.tick();
        this.setDeltaMovement(Vec3.ZERO);

        if (level().isClientSide) {
            if (tickCount % 3 == 0) {
                level().addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                        getX() + (random.nextDouble() - 0.5) * 0.25,
                        getY() + 0.42 + (random.nextDouble() - 0.5) * 0.18,
                        getZ() + (random.nextDouble() - 0.5) * 0.25,
                        0.0, 0.025, 0.0);
            }
            if (tickCount % 10 == 0 && getCharges() > 0) {
                level().addParticle(ParticleTypes.SOUL,
                        getX() + (random.nextDouble() - 0.5) * 0.3,
                        getY() + 0.55,
                        getZ() + (random.nextDouble() - 0.5) * 0.3,
                        0.0, 0.03, 0.0);
            }
            if (hasSoulLure() && tickCount % 20 == 0 && getCharges() > 0) {
                // Subtle beckoning lure ring pulse around the decoy lantern
                for (int i = 0; i < 8; i++) {
                    double a = (Math.PI * 2.0 * i) / 8.0 + tickCount * 0.05;
                    double dx = Math.cos(a);
                    double dz = Math.sin(a);
                    level().addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                            getX() + dx * 0.55, getY() + 0.42, getZ() + dz * 0.55,
                            dx * 0.08, 0.01, dz * 0.08);
                }
            }
            if (isInfinite() && tickCount % 6 == 0) {
                level().addParticle(ParticleTypes.WITCH,
                        getX() + (random.nextDouble() - 0.5) * 0.32,
                        getY() + 0.48 + (random.nextDouble() - 0.5) * 0.2,
                        getZ() + (random.nextDouble() - 0.5) * 0.32,
                        0.0, 0.02, 0.0);
            }
            return;
        }

        if (!(level() instanceof ServerLevel sl) || finished) return;

        if (mobHitCooldown > 0) {
            mobHitCooldown--;
        }

        // If this entity was unloaded and its owner's item already auto-unlocked, discard silently to prevent duplicates!
        if (SoulLanternItem.consumeOrphanedUnlock(getUUID())) {
            finished = true;
            discard();
            return;
        }

        // Auto-recall if owner switches dimension, walks >96m away, or (for infinite creative lanterns) goes offline!
        if (ownerUuid != null && tickCount % 20 == 0) {
            ServerPlayer ownerPlayer = sl.getServer().getPlayerList().getPlayer(ownerUuid);
            if (ownerPlayer != null) {
                if (ownerPlayer.level() != sl || ownerPlayer.distanceToSqr(this) > MAX_OWNER_DISTANCE * MAX_OWNER_DISTANCE) {
                    finishDeployment(sl, true);
                    return;
                }
            } else if (isInfinite()) {
                finishDeployment(sl, true);
                return;
            }
        }

        int pulse = getFirePulse();
        if (pulse > 0) {
            this.entityData.set(DATA_FIRE_PULSE, pulse - 1);
        }

        // Tiny beat after final volley so launch flash & sound finish before dissipating
        if (depleteDelay >= 0) {
            depleteDelay--;
            if (depleteDelay < 0) {
                finishDeployment(sl, false);
            }
            return;
        }

        if (getCharges() <= 0) {
            finishDeployment(sl, false);
            return;
        }

        // Soul Lure (诱魂 I): actively redirect nearby hostile mobs to prioritize targeting this lantern
        if (hasSoulLure() && (tickCount == 1 || tickCount % LURE_INTERVAL_TICKS == 0)) {
            lureNearbyHostiles(sl);
        }

        fireTicker++;
        if (fireTicker >= FIRST_VOLLEY_DELAY && (fireTicker - FIRST_VOLLEY_DELAY) % VOLLEY_INTERVAL_TICKS == 0) {
            fireSoulBurnVolley(sl);
        }
    }

    private void fireSoulBurnVolley(ServerLevel sl) {
        boolean infinite = isInfinite();
        int charges = infinite ? SoulLanternItem.MAX_CHARGES : getCharges();
        if (charges <= 0) {
            depleteDelay = 0;
            return;
        }

        Entity owner = ownerUuid != null ? sl.getEntity(ownerUuid) : null;
        LivingEntity livingOwner = owner instanceof LivingEntity l ? l : null;
        AABB searchBox = getBoundingBox().inflate(RANGE);
        double maxDistSqr = RANGE * RANGE;

        List<LivingEntity> candidates = sl.getEntitiesOfClass(LivingEntity.class, searchBox, e -> {
            if (e instanceof SoulLanternEntity) return false;
            if (!e.isAlive() || e.isSpectator()) return false;
            if (!(e instanceof Enemy)) return false;
            if (owner != null && (e == owner || e.isAlliedTo(owner))) return false;
            if (e instanceof TamableAnimal pet && ownerUuid != null && ownerUuid.equals(pet.getOwnerUUID())) {
                return false;
            }
            return e.distanceToSqr(this) <= maxDistSqr;
        });

        int stacksPerShot = 1 + (livingOwner != null ? SoulStaffItem.getHeldSoulKindleLevel(livingOwner) : 0);
        List<Vec3> cometTargets = new ArrayList<>(SHOTS_PER_VOLLEY);
        int shotsFired = 0;

        // Per-shot strict target priority (highest -> lowest), scaled by stacksPerShot (1 + Soul Intensify):
        //   0) 0 applications (burnLevel == 0)                       — nearest
        //   1) 1 application  (1 .. stacksPerShot)                   — lowest burnLevel, then nearest
        //   2) Unprimed TNT   (lazy-scanned only when needed)        — nearest
        //   3) 2+ applications (ascending application count, then burnLevel, then nearest)
        List<BlockPos> tntTargets = null;
        int tntCursor = 0;

        while (shotsFired < SHOTS_PER_VOLLEY && (infinite || charges > 0)) {
            LivingEntity bestTier0 = null;
            double bestTier0Dist = Double.MAX_VALUE;

            LivingEntity bestTier1 = null;
            int bestTier1Lvl = Integer.MAX_VALUE;
            double bestTier1Dist = Double.MAX_VALUE;

            LivingEntity bestTier2Plus = null;
            int bestTier2Apps = Integer.MAX_VALUE;
            int bestTier2Lvl = Integer.MAX_VALUE;
            double bestTier2Dist = Double.MAX_VALUE;

            for (LivingEntity mob : candidates) {
                if (!mob.isAlive()) continue;
                int burnLevel = SoulBurnHelper.getSoulBurnLevel(mob);
                int apps = burnLevel <= 0 ? 0 : (burnLevel + stacksPerShot - 1) / stacksPerShot;
                double dist = mob.distanceToSqr(this);

                if (apps == 0) {
                    if (dist < bestTier0Dist) {
                        bestTier0Dist = dist;
                        bestTier0 = mob;
                    }
                } else if (apps == 1) {
                    if (burnLevel < bestTier1Lvl || (burnLevel == bestTier1Lvl && dist < bestTier1Dist)) {
                        bestTier1Lvl = burnLevel;
                        bestTier1Dist = dist;
                        bestTier1 = mob;
                    }
                } else {
                    if (apps < bestTier2Apps
                            || (apps == bestTier2Apps && burnLevel < bestTier2Lvl)
                            || (apps == bestTier2Apps && burnLevel == bestTier2Lvl && dist < bestTier2Dist)) {
                        bestTier2Apps = apps;
                        bestTier2Lvl = burnLevel;
                        bestTier2Dist = dist;
                        bestTier2Plus = mob;
                    }
                }
            }

            // Priority 0 & 1: 0-application (unburned) mobs, then 1-application mobs
            LivingEntity chosenMob = bestTier0 != null ? bestTier0 : bestTier1;
            if (chosenMob != null) {
                if (!infinite) charges -= Math.min(charges, COST_PER_SHOT);
                shotsFired++;
                SoulBurnHelper.addSoulBurnStacks(chosenMob, SOUL_BURN_DURATION, stacksPerShot);
                cometTargets.add(new Vec3(chosenMob.getX(), chosenMob.getY() + chosenMob.getBbHeight() * 0.55, chosenMob.getZ()));
                continue;
            }

            // Priority 2: Unprimed TNT (higher priority than 2+ application mobs!)
            if (tntTargets == null) {
                tntTargets = findNearbyTnt(sl, SHOTS_PER_VOLLEY - shotsFired);
            }
            boolean ignitedTnt = false;
            while (tntCursor < tntTargets.size()) {
                BlockPos tntPos = tntTargets.get(tntCursor++);
                if (SoulBurnHelper.igniteSoulTnt(sl, tntPos, livingOwner)) {
                    if (!infinite) charges -= Math.min(charges, COST_PER_SHOT);
                    shotsFired++;
                    cometTargets.add(Vec3.atCenterOf(tntPos));
                    ignitedTnt = true;
                    break;
                }
            }
            if (ignitedTnt) {
                continue;
            }

            // Priority 3: 2-application mobs, then 3+ application mobs (ascending)
            if (bestTier2Plus != null) {
                if (!infinite) charges -= Math.min(charges, COST_PER_SHOT);
                shotsFired++;
                SoulBurnHelper.addSoulBurnStacks(bestTier2Plus, SOUL_BURN_DURATION, stacksPerShot);
                cometTargets.add(new Vec3(bestTier2Plus.getX(), bestTier2Plus.getY() + bestTier2Plus.getBbHeight() * 0.55, bestTier2Plus.getZ()));
                continue;
            }

            // No more eligible targets (mobs or TNT) in range
            break;
        }

        if (shotsFired > 0) {
            int finalCharges = infinite ? SoulLanternItem.MAX_CHARGES : charges;
            setCharges(finalCharges);
            syncLinkedItem(sl, finalCharges, true);
            this.entityData.set(DATA_FIRE_PULSE, 8);

            double sx = getX();
            double sy = getY() + 0.45;
            double sz = getZ();
            sl.playSound(null, sx, sy, sz, SoundEvents.SOUL_ESCAPE.value(), SoundSource.NEUTRAL, 0.95F, 1.4F);
            sl.playSound(null, sx, sy, sz, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 0.75F, 1.6F);

            PacketDistributor.sendToPlayersNear(sl, null, sx, sy, sz, 48.0,
                    new SoulBurstVfxPayload(sx, sy, sz, 1.6F, SoulBurstVfxPayload.STYLE_LANTERN_VOLLEY, cometTargets));

            if (!infinite && finalCharges <= 0) {
                depleteDelay = 4;
            }
        }
    }

    /**
     * Fast chunk-section palette-filtered search for unprimed {@link Blocks#TNT} within {@link #RANGE}.
     */
    private List<BlockPos> findNearbyTnt(ServerLevel sl, int maxNeeded) {
        if (maxNeeded <= 0) return List.of();
        int minX = (int) Math.floor(getX() - RANGE);
        int maxX = (int) Math.floor(getX() + RANGE);
        int minY = Math.max(sl.getMinBuildHeight(), (int) Math.floor(getY() - RANGE));
        int maxY = Math.min(sl.getMaxBuildHeight() - 1, (int) Math.floor(getY() + RANGE));
        int minZ = (int) Math.floor(getZ() - RANGE);
        int maxZ = (int) Math.floor(getZ() + RANGE);

        int minCx = minX >> 4;
        int maxCx = maxX >> 4;
        int minCz = minZ >> 4;
        int maxCz = maxZ >> 4;
        int minSec = sl.getSectionIndex(minY);
        int maxSec = sl.getSectionIndex(maxY);

        double maxDistSqr = RANGE * RANGE;
        List<BlockPos> found = new ArrayList<>();

        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                LevelChunk chunk = sl.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                LevelChunkSection[] sections = chunk.getSections();
                for (int secIdx = minSec; secIdx <= maxSec; secIdx++) {
                    if (secIdx < 0 || secIdx >= sections.length) continue;
                    LevelChunkSection section = sections[secIdx];
                    if (section == null || section.hasOnlyAir() || !section.maybeHas(s -> s.is(Blocks.TNT))) {
                        continue;
                    }
                    int baseY = sl.getSectionYFromSectionIndex(secIdx) << 4;
                    int lx0 = Math.max(0, minX - (cx << 4));
                    int lx1 = Math.min(15, maxX - (cx << 4));
                    int ly0 = Math.max(0, minY - baseY);
                    int ly1 = Math.min(15, maxY - baseY);
                    int lz0 = Math.max(0, minZ - (cz << 4));
                    int lz1 = Math.min(15, maxZ - (cz << 4));

                    for (int ly = ly0; ly <= ly1; ly++) {
                        int wy = baseY + ly;
                        double dy = (wy + 0.5) - getY();
                        double dy2 = dy * dy;
                        if (dy2 > maxDistSqr) continue;
                        for (int lz = lz0; lz <= lz1; lz++) {
                            int wz = (cz << 4) + lz;
                            double dz = (wz + 0.5) - getZ();
                            double dyz2 = dy2 + dz * dz;
                            if (dyz2 > maxDistSqr) continue;
                            for (int lx = lx0; lx <= lx1; lx++) {
                                if (!section.getBlockState(lx, ly, lz).is(Blocks.TNT)) continue;
                                int wx = (cx << 4) + lx;
                                double dx = (wx + 0.5) - getX();
                                if (dx * dx + dyz2 <= maxDistSqr) {
                                    found.add(new BlockPos(wx, wy, wz));
                                }
                            }
                        }
                    }
                }
            }
        }

        if (found.size() > 1) {
            found.sort(Comparator.comparingDouble(p -> distanceToSqr(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5)));
        }
        return found.size() > maxNeeded ? found.subList(0, maxNeeded) : found;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.isRemoved() || finished) return false;
        if (level().isClientSide) return true;
        if (!(level() instanceof ServerLevel sl)) return false;

        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            finishDeployment(sl, false);
            return true;
        }

        Entity attacker = source.getEntity();
        Entity direct = source.getDirectEntity();

        // Player interaction:
        // - Direct punch or player arrow cleanly recalls the lantern (preserving remaining charges).
        // - Friendly Soul Burst / Lantern Nova / Soul Fireball / Soul TNT splashes are ignored.
        if (attacker instanceof Player) {
            if (ModDamageTypes.isSoulDamage(source)
                    || direct instanceof SoulFireballEntity
                    || direct instanceof PrimedTnt) {
                return false;
            }
            if (direct instanceof Player || direct instanceof AbstractArrow) {
                finishDeployment(sl, true);
                return true;
            }
            return false;
        }

        // Ignore passive environmental damage (fire, lava, suffocation, drowning, fall, cactus)
        if (attacker == null && direct == null && !source.is(DamageTypeTags.IS_EXPLOSION)) {
            return false;
        }

        // Hostile mob melee / projectile / explosion hits:
        // Absorb damage into Soul Charges with a brief hit cooldown instead of instant 1-hit removal!
        if (mobHitCooldown > 0) {
            return false;
        }
        mobHitCooldown = 10;
        this.setHealth(this.getMaxHealth());
        this.entityData.set(DATA_FIRE_PULSE, Math.max(getFirePulse(), 6));

        sl.playSound(null, getX(), getY() + 0.4, getZ(),
                SoundEvents.LANTERN_HIT, SoundSource.BLOCKS, 0.9F, 1.15F + sl.random.nextFloat() * 0.2F);
        sl.playSound(null, getX(), getY() + 0.4, getZ(),
                SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.BLOCKS, 0.65F, 1.35F);
        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 0.45, getZ(), 8, 0.24, 0.24, 0.24, 0.04);

        if (!isInfinite()) {
            int loss = Math.max(1, Mth.ceil(Math.max(1.0F, amount) * 0.4F));
            int next = Math.max(0, getCharges() - loss);
            setCharges(next);
            syncLinkedItem(sl, next, next > 0);
            if (next <= 0) {
                finishDeployment(sl, false);
            }
        }
        return true;
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide) {
            Set<SoulLanternEntity> set = ACTIVE_BY_DIM.get(level().dimension());
            if (set != null) {
                set.remove(this);
            }
        }
        if (!finished && reason.shouldDestroy() && level() instanceof ServerLevel sl) {
            finished = true;
            int remaining = getCharges();
            ServerPlayer holder = syncLinkedItem(sl, remaining, false);
            if (holder == null) {
                SoulLanternItem.recordCompleted(getUUID(), remaining);
            }
        }
        super.remove(reason);
    }

    /**
     * Dissipates the floating lantern with NO item drop and unlocks the linked lantern stack
     * inside the player's inventory with its exact remaining charges!
     */
    private void finishDeployment(ServerLevel sl, boolean recalled) {
        if (finished) return;
        finished = true;

        int remaining = getCharges();
        ServerPlayer holder = syncLinkedItem(sl, remaining, false);
        if (holder == null) {
            SoulLanternItem.recordCompleted(getUUID(), remaining);
        }

        // A lantern that experienced Lantern Nova triggers one final non-destructive blast (same level) upon expiring naturally
        if (!recalled && this.novaLevel > 0) {
            LivingEntity caster = holder != null
                    ? holder
                    : (ownerUuid != null ? sl.getServer().getPlayerList().getPlayer(ownerUuid) : null);
            detonateNonDestructiveTntBlast(sl, caster, this.novaLevel, false);
        }

        sl.playSound(null, getX(), getY() + 0.4, getZ(), SoundEvents.LANTERN_BREAK, SoundSource.BLOCKS, 0.85F, recalled ? 1.25F : 1.0F);
        sl.playSound(null, getX(), getY() + 0.4, getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.BLOCKS, 0.75F, 1.35F);
        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 0.4, getZ(), 14, 0.25, 0.25, 0.25, 0.04);
        sl.sendParticles(ParticleTypes.SOUL, getX(), getY() + 0.45, getZ(), 6, 0.2, 0.2, 0.2, 0.03);

        if (recalled && ownerUuid != null) {
            ServerPlayer ownerPlayer = sl.getServer().getPlayerList().getPlayer(ownerUuid);
            if (ownerPlayer != null) {
                ownerPlayer.playNotifySound(SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.4F, 1.35F);
            }
        }
        discard();
    }

    /**
     * Synchronizes charges (and optional unlock) directly onto the linked {@link SoulLanternItem} stack
     * in the owner's inventory (or any online player's inventory if traded), and immediately updates
     * any mirrored mainhand {@link SoulStaffItem} bar!
     */
    @Nullable
    private ServerPlayer syncLinkedItem(ServerLevel sl, int charges, boolean keepDeployed) {
        UUID id = getUUID();
        if (ownerUuid != null) {
            ServerPlayer owner = sl.getServer().getPlayerList().getPlayer(ownerUuid);
            if (owner != null && applyToPlayer(owner, id, charges, keepDeployed)) {
                return owner;
            }
        }
        for (ServerPlayer other : sl.getServer().getPlayerList().getPlayers()) {
            if (other.getUUID().equals(ownerUuid)) continue;
            if (applyToPlayer(other, id, charges, keepDeployed)) {
                return other;
            }
        }
        return null;
    }

    private static boolean applyToPlayer(ServerPlayer player, UUID entityId, int charges, boolean keepDeployed) {
        ItemStack linked = SoulLanternItem.findLinkedStack(player, entityId);
        if (linked.isEmpty()) return false;
        SoulLanternItem.setCharges(linked, charges);
        if (!keepDeployed) {
            SoulLanternItem.clearDeployedId(linked);
        }
        // Immediately refresh mirrored charge bar on mainhand Soul Staff if dual-wielding!
        SoulStaffItem.syncBarFromOffhand(player.getMainHandItem(), player);
        return true;
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setHealth(this.getMaxHealth());
        setInfinite(tag.getBoolean("Infinite"));
        setSoulLure(tag.getBoolean("SoulLure"));
        setCharges(tag.getInt("Charges"));
        fireTicker = tag.getInt("FireTicker");
        depleteDelay = tag.contains("DepleteDelay") ? tag.getInt("DepleteDelay") : -1;
        setLanternNovaEnchantLevel(tag.getInt("NovaEnchantLevel"));
        int loadedNova = tag.contains("NovaLevel") ? tag.getInt("NovaLevel") : (tag.getBoolean("NovaTriggered") ? 1 : 0);
        novaLevel = loadedNova > 0 ? Mth.clamp(loadedNova, 1, MAX_NOVA_LEVEL) : 0;
        novaRefilled = tag.getBoolean("NovaRefilled");
        siphonLevel = Math.max(0, tag.getInt("SiphonLevel"));
        if (tag.hasUUID("Owner")) {
            ownerUuid = tag.getUUID("Owner");
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (isInfinite()) {
            tag.putBoolean("Infinite", true);
        }
        if (hasSoulLure()) {
            tag.putBoolean("SoulLure", true);
        }
        tag.putInt("Charges", getCharges());
        tag.putInt("FireTicker", fireTicker);
        tag.putInt("DepleteDelay", depleteDelay);
        if (lanternNovaEnchantLevel > 0) {
            tag.putInt("NovaEnchantLevel", lanternNovaEnchantLevel);
        }
        if (novaLevel > 0) {
            tag.putInt("NovaLevel", novaLevel);
        }
        if (novaRefilled) {
            tag.putBoolean("NovaRefilled", true);
        }
        if (siphonLevel > 0) {
            tag.putInt("SiphonLevel", siphonLevel);
        }
        if (ownerUuid != null) {
            tag.putUUID("Owner", ownerUuid);
        }
    }
}
