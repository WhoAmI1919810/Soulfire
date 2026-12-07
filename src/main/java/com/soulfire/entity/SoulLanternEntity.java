package com.soulfire.entity;

import com.soulfire.item.SoulLanternItem;
import com.soulfire.item.SoulStaffItem;
import com.soulfire.network.SoulBurstVfxPayload;
import com.soulfire.registry.ModDamageTypes;
import com.soulfire.registry.ModEntities;
import com.soulfire.soul.SoulBurnHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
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
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Deployed Soul-Catching Lantern Entity (实体态招魂提灯):
 * - Linked to the disabled Soul-Catching Lantern ItemStack remaining in the player's inventory.
 * - Continuously syncs remaining charges live into the linked inventory stack (and mirrored Soul Staff bar!).
 * - Every 1 second (20t), fires up to 3 comets within 32 blocks (2 stored charges per shot;
 *   if 1 residual ember remains, uses it for 1 final shot so odd charges never get stranded):
 *     * Applies ONLY the {@code soulfire:soul_burn} status effect to mobs (NEVER Soul Fire flames!).
 *     * Priority: distinct unburned hostile mobs -> distinct burned hostile mobs -> distinct TNT -> cycle mobs.
 * - When depleted, punched to recall, or if owner moves >96m / changes dimension, dissipates cleanly
 *   with NO item drop and unlocks the player's inventory lantern with exact remaining charges!
 */
public class SoulLanternEntity extends Entity {
    public static final double RANGE = 32.0;
    public static final double MAX_OWNER_DISTANCE = 96.0;
    public static final int VOLLEY_INTERVAL_TICKS = 20; // 1 second
    public static final int FIRST_VOLLEY_DELAY = 10;    // 0.5s after placement
    public static final int SHOTS_PER_VOLLEY = 3;
    public static final int COST_PER_SHOT = 2;
    public static final int SOUL_BURN_DURATION = 120;

    private static final EntityDataAccessor<Integer> DATA_CHARGES =
            SynchedEntityData.defineId(SoulLanternEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FIRE_PULSE =
            SynchedEntityData.defineId(SoulLanternEntity.class, EntityDataSerializers.INT);

    @Nullable
    private UUID ownerUuid;
    private int fireTicker = 0;
    private int depleteDelay = -1;
    private boolean finished = false;
    private boolean novaTriggered = false;
    private boolean novaRefilled = false;

    public SoulLanternEntity(EntityType<? extends SoulLanternEntity> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
    }

    public SoulLanternEntity(Level level, double x, double y, double z, int charges, @Nullable UUID ownerUuid) {
        this(ModEntities.SOUL_LANTERN.get(), level);
        this.setPos(x, y, z);
        this.setCharges(charges);
        this.ownerUuid = ownerUuid;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_CHARGES, SoulLanternItem.MAX_CHARGES);
        builder.define(DATA_FIRE_PULSE, 0);
    }

    public int getCharges() {
        return this.entityData.get(DATA_CHARGES);
    }

    public void setCharges(int charges) {
        this.entityData.set(DATA_CHARGES, Math.max(0, Math.min(SoulLanternItem.MAX_CHARGES, charges)));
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

    /**
     * Triggered by the Soul Staff's {@code soulfire:lantern_nova} enchantment when the player casts Soul Burst:
     * unleashes a non-destructive explosion matching vanilla TNT power (4.0F -> 8.0m radius & exact TNT damage/knockback
     * formula), ignites nearby TNT blocks as non-destructive Soul TNT, refills this lantern to full capacity (32/32)
     * AT MOST ONCE per deployed instance, marks this lantern to detonate once more when it naturally expires, and
     * returns total actual HP/absorption damage dealt so it counts toward Soul Burst damage & cooldown reduction.
     */
    public float triggerNovaExplosion(ServerLevel sl, Player caster) {
        if (finished || !this.isAlive()) return 0.0F;

        this.novaTriggered = true;

        // Each deployed lantern instance may only refill its Soul Embers once (do not waste it if already at 32/32)
        boolean didRefill = false;
        if (!this.novaRefilled && (getCharges() < SoulLanternItem.MAX_CHARGES || this.depleteDelay >= 0)) {
            this.novaRefilled = true;
            didRefill = true;
            setCharges(SoulLanternItem.MAX_CHARGES);
            this.depleteDelay = -1;
            syncLinkedItem(sl, SoulLanternItem.MAX_CHARGES, true);
        }
        this.entityData.set(DATA_FIRE_PULSE, 12);

        return detonateNonDestructiveTntBlast(sl, caster, didRefill);
    }

    /**
     * Unleashes a non-destructive blue-flame explosion matching vanilla TNT (radius 4.0F -> 8.0m entity range and exact
     * {@code ExplosionDamageCalculator} damage/knockback), converts TNT blocks in range into non-destructive Soul TNT,
     * and returns total actual HP/absorption damage dealt to living targets.
     */
    private float detonateNonDestructiveTntBlast(ServerLevel sl, @Nullable LivingEntity caster, boolean withRefillChime) {
        final float tntRadius = 4.0F;
        final double blastDiameter = tntRadius * 2.0D; // Vanilla TNT entity blast radius = 8.0 blocks
        final double blastDiameterSqr = blastDiameter * blastDiameter;
        Vec3 center = new Vec3(getX(), getY() + 0.45, getZ());
        UUID protectedOwner = caster != null ? caster.getUUID() : this.ownerUuid;

        sl.gameEvent(this, GameEvent.EXPLODE, center);

        AABB blastBox = new AABB(center, center).inflate(blastDiameter + 1.0);
        List<LivingEntity> victims = sl.getEntitiesOfClass(LivingEntity.class, blastBox, candidate -> {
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

            // Exact vanilla ExplosionDamageCalculator.getEntityDamageAmount formula for TNT (radius 4.0F, diameter 8.0F)
            float rawDamage = (float) ((impact * impact + impact) / 2.0D * 7.0D * blastDiameter + 1.0D);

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
            }

            // Vanilla TNT radial knockback scaled by EXPLOSION_KNOCKBACK_RESISTANCE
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
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    public boolean isPushable() {
        return false;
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
            return;
        }

        if (!(level() instanceof ServerLevel sl) || finished) return;

        // If this entity was unloaded and its owner's item already auto-unlocked, discard silently to prevent duplicates!
        if (SoulLanternItem.consumeOrphanedUnlock(getUUID())) {
            finished = true;
            discard();
            return;
        }

        // Auto-recall if owner switches dimension or walks >96m away (so the item never gets permanently stuck!)
        if (ownerUuid != null && tickCount % 20 == 0) {
            ServerPlayer ownerPlayer = sl.getServer().getPlayerList().getPlayer(ownerUuid);
            if (ownerPlayer != null) {
                if (ownerPlayer.level() != sl || ownerPlayer.distanceToSqr(this) > MAX_OWNER_DISTANCE * MAX_OWNER_DISTANCE) {
                    finishDeployment(sl, true);
                    return;
                }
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

        fireTicker++;
        if (fireTicker >= FIRST_VOLLEY_DELAY && (fireTicker - FIRST_VOLLEY_DELAY) % VOLLEY_INTERVAL_TICKS == 0) {
            fireSoulBurnVolley(sl);
        }
    }

    private void fireSoulBurnVolley(ServerLevel sl) {
        int charges = getCharges();
        if (charges <= 0) {
            depleteDelay = 0;
            return;
        }

        Entity owner = ownerUuid != null ? sl.getEntity(ownerUuid) : null;
        LivingEntity livingOwner = owner instanceof LivingEntity l ? l : null;
        AABB searchBox = getBoundingBox().inflate(RANGE);
        double maxDistSqr = RANGE * RANGE;

        List<LivingEntity> candidates = sl.getEntitiesOfClass(LivingEntity.class, searchBox, e -> {
            if (!e.isAlive() || e.isSpectator()) return false;
            if (!(e instanceof Enemy)) return false;
            if (owner != null && (e == owner || e.isAlliedTo(owner))) return false;
            if (e instanceof TamableAnimal pet && ownerUuid != null && ownerUuid.equals(pet.getOwnerUUID())) {
                return false;
            }
            return e.distanceToSqr(this) <= maxDistSqr;
        });

        // Sort mobs: non-Soul-Burning strictly first, then nearest to farthest
        if (candidates.size() > 1) {
            candidates.sort(Comparator
                    .comparing((LivingEntity e) -> SoulBurnHelper.hasSoulBurn(e))
                    .thenComparingDouble(e -> e.distanceToSqr(this)));
        }

        // Only scan for TNT (lower priority than mobs) when fewer than SHOTS_PER_VOLLEY hostile mobs exist
        List<BlockPos> tntTargets = candidates.size() < SHOTS_PER_VOLLEY
                ? findNearbyTnt(sl, SHOTS_PER_VOLLEY - candidates.size())
                : List.of();

        if (candidates.isEmpty() && tntTargets.isEmpty()) {
            return;
        }

        int stacksPerShot = 1 + (livingOwner != null ? SoulStaffItem.getHeldSoulKindleLevel(livingOwner) : 0);
        List<Vec3> cometTargets = new ArrayList<>(SHOTS_PER_VOLLEY);
        int shotsFired = 0;

        // Pass 1: hit up to 3 distinct hostile mobs (unburned first, nearest -> farthest)
        for (int i = 0; i < candidates.size() && shotsFired < SHOTS_PER_VOLLEY && charges > 0; i++) {
            LivingEntity target = candidates.get(i);
            charges -= Math.min(charges, COST_PER_SHOT);
            shotsFired++;
            SoulBurnHelper.addSoulBurnStacks(target, SOUL_BURN_DURATION, stacksPerShot);
            cometTargets.add(new Vec3(target.getX(), target.getY() + target.getBbHeight() * 0.55, target.getZ()));
        }

        // Pass 2: if shots remain, ignite distinct nearest TNT blocks as non-destructive Soul TNT (lower priority than mobs)
        for (int i = 0; i < tntTargets.size() && shotsFired < SHOTS_PER_VOLLEY && charges > 0; i++) {
            BlockPos tntPos = tntTargets.get(i);
            if (SoulBurnHelper.igniteSoulTnt(sl, tntPos, livingOwner)) {
                charges -= Math.min(charges, COST_PER_SHOT);
                shotsFired++;
                cometTargets.add(Vec3.atCenterOf(tntPos));
            }
        }

        // Pass 3: if fewer than 3 distinct targets existed and at least 1 mob is in range, cycle extra shots onto mobs
        int cycleIdx = 0;
        while (shotsFired < SHOTS_PER_VOLLEY && charges > 0 && !candidates.isEmpty()) {
            LivingEntity target = candidates.get(cycleIdx % candidates.size());
            cycleIdx++;
            if (!target.isAlive()) {
                if (cycleIdx >= candidates.size() * SHOTS_PER_VOLLEY) break;
                continue;
            }
            charges -= Math.min(charges, COST_PER_SHOT);
            shotsFired++;
            SoulBurnHelper.addSoulBurnStacks(target, SOUL_BURN_DURATION, stacksPerShot);
            cometTargets.add(new Vec3(target.getX(), target.getY() + target.getBbHeight() * 0.55, target.getZ()));
        }

        if (shotsFired > 0) {
            setCharges(charges);
            syncLinkedItem(sl, charges, true);
            this.entityData.set(DATA_FIRE_PULSE, 8);

            double sx = getX();
            double sy = getY() + 0.45;
            double sz = getZ();
            sl.playSound(null, sx, sy, sz, SoundEvents.SOUL_ESCAPE.value(), SoundSource.NEUTRAL, 0.95F, 1.4F);
            sl.playSound(null, sx, sy, sz, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 0.75F, 1.6F);

            PacketDistributor.sendToPlayersNear(sl, null, sx, sy, sz, 48.0,
                    new SoulBurstVfxPayload(sx, sy, sz, 1.6F, SoulBurstVfxPayload.STYLE_LANTERN_VOLLEY, cometTargets));

            if (charges <= 0) {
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

        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (level() instanceof ServerLevel sl) {
                finishDeployment(sl, false);
            } else {
                discard();
            }
            return true;
        }

        if (level() instanceof ServerLevel sl) {
            finishDeployment(sl, true);
        }
        return true;
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!finished && reason.shouldDestroy() && level() instanceof ServerLevel sl) {
            finished = true;
            int remaining = getCharges();
            ServerPlayer holder = syncLinkedItem(sl, remaining, false);
            if (holder == null) {
                SoulLanternItem.recordCompleted(getUUID(), remaining);
            } else {
                notifyDualWieldReverted(holder, remaining, remaining > 0);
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
        } else {
            notifyDualWieldReverted(holder, remaining, recalled);
        }

        // A lantern that experienced Lantern Nova triggers one final non-destructive TNT blast upon expiring naturally
        if (!recalled && this.novaTriggered) {
            LivingEntity caster = holder != null
                    ? holder
                    : (ownerUuid != null ? sl.getServer().getPlayerList().getPlayer(ownerUuid) : null);
            detonateNonDestructiveTntBlast(sl, caster, false);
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

    private static void notifyDualWieldReverted(ServerPlayer holder, int remaining, boolean recalled) {
        if (holder.getMainHandItem().getItem() instanceof SoulStaffItem
                && holder.getOffhandItem().getItem() instanceof SoulLanternItem
                && !SoulLanternItem.isDeployed(holder.getOffhandItem())) {
            Component notice = recalled
                    ? Component.translatable("message.soulfire.staff_lantern_recalled", remaining, SoulLanternItem.MAX_CHARGES)
                    : Component.translatable("message.soulfire.staff_lantern_depleted");
            holder.displayClientMessage(notice.copy().withStyle(ChatFormatting.GRAY), true);
        }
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
    protected void readAdditionalSaveData(CompoundTag tag) {
        setCharges(tag.getInt("Charges"));
        fireTicker = tag.getInt("FireTicker");
        depleteDelay = tag.contains("DepleteDelay") ? tag.getInt("DepleteDelay") : -1;
        novaTriggered = tag.getBoolean("NovaTriggered");
        novaRefilled = tag.getBoolean("NovaRefilled");
        if (tag.hasUUID("Owner")) {
            ownerUuid = tag.getUUID("Owner");
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Charges", getCharges());
        tag.putInt("FireTicker", fireTicker);
        tag.putInt("DepleteDelay", depleteDelay);
        if (novaTriggered) {
            tag.putBoolean("NovaTriggered", true);
        }
        if (novaRefilled) {
            tag.putBoolean("NovaRefilled", true);
        }
        if (ownerUuid != null) {
            tag.putUUID("Owner", ownerUuid);
        }
    }
}
