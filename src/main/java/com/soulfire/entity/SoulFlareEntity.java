package com.soulfire.entity;

import com.soulfire.registry.ModEntities;
import com.soulfire.registry.ModItems;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Soul Flare Rocket Entity (灵魂烟花侦察弹): rises skyward, detonates in a soul-fire firework
 * and reveals all hostile mobs in a 32-block radius below with Glowing (12s).
 *
 * <p>Network model (mirrors vanilla {@code FireworkRocketEntity}):
 * the server only broadcasts {@link EntityEvent#FIREWORKS_EXPLODE} and then {@code discard()}s;
 * every visual / audio layer is generated locally on each tracking client inside
 * {@link #handleEntityEvent(byte)} and {@link #tick()}. No client-only classes are referenced,
 * so this class stays dedicated-server safe.
 */
public class SoulFlareEntity extends Entity implements ItemSupplier {
    private static final int FUSE_TICKS = 30;

    // Scout parameters (gameplay values — unchanged)
    private static final double SCAN_HORIZONTAL = 32.0;
    private static final double SCAN_BELOW = 40.0;
    private static final double SCAN_ABOVE = 16.0;
    private static final int GLOWING_TICKS = 240;
    /** Client-side cap on head-marker particle bursts, keeps mob-dense areas smooth. */
    private static final int MAX_MARKED_MOB_FX = 24;

    // Soul-fire / abyssal cobalt palette
    private static final int ICE_WHITE = 0xEAFEFF;
    private static final int ELECTRIC_CYAN = 0x7EF5FF;
    private static final int SOUL_CYAN = 0x2FDCF7;
    private static final int COLD_BLUE = 0x17AEE9;
    private static final int COBALT = 0x1A7ED6;
    private static final int DEEP_COBALT = 0x1F56B8;
    private static final int ABYSS = 0x13205C;

    /**
     * Three staggered layers (vanilla Starter spawns one explosion every 2 ticks):
     * 1) ice-white core starburst (also tints the vanilla FLASH),
     * 2) large cold-flame sphere with trails fading into deep cobalt,
     * 3) small twinkling glitter shell for the crackling afterglow.
     */
    private static final List<FireworkExplosion> SOUL_FLARE_EXPLOSIONS = List.of(
            new FireworkExplosion(FireworkExplosion.Shape.BURST,
                    IntList.of(ICE_WHITE, ELECTRIC_CYAN),
                    IntList.of(SOUL_CYAN),
                    false, false),
            new FireworkExplosion(FireworkExplosion.Shape.LARGE_BALL,
                    IntList.of(SOUL_CYAN, COLD_BLUE, ELECTRIC_CYAN),
                    IntList.of(COBALT, DEEP_COBALT, ABYSS),
                    true, false),
            new FireworkExplosion(FireworkExplosion.Shape.SMALL_BALL,
                    IntList.of(ELECTRIC_CYAN, ICE_WHITE),
                    IntList.of(DEEP_COBALT, ABYSS),
                    false, true)
    );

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
            spawnAscentTrail();
            return;
        }

        if (age >= FUSE_TICKS || verticalCollision || horizontalCollision) {
            detonate((ServerLevel) level());
        }
    }

    // ------------------------------------------------------------------
    // Server
    // ------------------------------------------------------------------

    /**
     * Same ordering as vanilla {@code FireworkRocketEntity.explode()}: broadcast the entity event
     * while the entity is still tracked, then discard. The event packet is queued to every tracking
     * connection before the remove-entity packet, so all watchers reliably receive it.
     * Blast/twinkle sounds are NOT played here — the client-side firework Starter already plays them.
     */
    private void detonate(ServerLevel sl) {
        if (isRemoved()) return;
        sl.broadcastEntityEvent(this, EntityEvent.FIREWORKS_EXPLODE);
        gameEvent(GameEvent.EXPLODE);
        revealHostiles(sl);
        discard();
    }

    private void revealHostiles(ServerLevel sl) {
        List<LivingEntity> hostiles = sl.getEntitiesOfClass(LivingEntity.class, scanBox(),
                e -> e.isAlive() && e instanceof Enemy);
        for (LivingEntity mob : hostiles) {
            mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, GLOWING_TICKS, 0, false, true, true));
        }
    }

    private AABB scanBox() {
        return new AABB(getX() - SCAN_HORIZONTAL, getY() - SCAN_BELOW, getZ() - SCAN_HORIZONTAL,
                getX() + SCAN_HORIZONTAL, getY() + SCAN_ABOVE, getZ() + SCAN_HORIZONTAL);
    }

    // ------------------------------------------------------------------
    // Client (all calls below are common Level API; no net.minecraft.client imports)
    // ------------------------------------------------------------------

    @Override
    public void handleEntityEvent(byte id) {
        if (id == EntityEvent.FIREWORKS_EXPLODE && level().isClientSide) {
            double x = getX(), y = getY(), z = getZ();
            // Vanilla firework bloom: flash, 3D shells, trails, twinkle + its own blast/twinkle sounds.
            level().createFireworks(x, y, z, 0.0, 0.0, 0.0, SOUL_FLARE_EXPLOSIONS);
            spawnSoulBloom(x, y, z);
            markRevealedHostiles();
            // Only the soul layer is added; LARGE_BLAST / TWINKLE come from FireworkParticles.Starter.
            level().playLocalSound(x, y, z, SoundEvents.SOUL_ESCAPE.value(), SoundSource.AMBIENT,
                    4.0F, 1.2F + random.nextFloat() * 0.15F, true);
            return;
        }
        super.handleEntityEvent(id);
    }

    /** Rocket exhaust + a thin cyan helix of soul flame sparks. */
    private void spawnAscentTrail() {
        Level level = level();
        RandomSource rand = random;
        Vec3 motion = getDeltaMovement();
        double x = getX(), y = getY(), z = getZ();

        // Vanilla-style firework exhaust streaming back along the flight path
        level.addParticle(ParticleTypes.FIREWORK, x, y, z,
                rand.nextGaussian() * 0.04, -motion.y * 0.45, rand.nextGaussian() * 0.04);

        // Two-strand helix of soul flame hugging the rocket body
        double spin = age * 0.85;
        for (int strand = 0; strand < 2; strand++) {
            double a = spin + strand * Math.PI;
            double ox = Math.cos(a) * 0.18;
            double oz = Math.sin(a) * 0.18;
            level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, x + ox, y - 0.1, z + oz,
                    ox * 0.15, -motion.y * 0.12, oz * 0.15);
        }

        // Occasional falling ember spark
        if (rand.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, x, y - 0.2, z,
                    rand.nextGaussian() * 0.03, -0.08 - rand.nextDouble() * 0.05, rand.nextGaussian() * 0.03);
        }
    }

    /** Soul-fire signature layers on top of the vanilla bloom; client-local, zero packets. */
    private void spawnSoulBloom(double x, double y, double z) {
        Level level = level();
        RandomSource rand = random;

        // Ring 1: flat, fast-expanding soul flame halo
        spawnFlameRing(x, y, z, 40, 0.46, 0.0, 0.0);
        // Ring 2: tilted, slower inner ring for depth (tilt axis varies per flare)
        double tiltYaw = (getId() % 16) * (Math.PI / 8.0);
        spawnFlameRing(x, y, z, 32, 0.34, Math.toRadians(38.0), tiltYaw);

        // Rising wisps of souls drifting out of the core
        for (int i = 0; i < 14; i++) {
            double a = rand.nextDouble() * Math.PI * 2.0;
            double h = 0.03 + rand.nextDouble() * 0.06;
            level.addAlwaysVisibleParticle(i % 3 == 0 ? ParticleTypes.SCULK_SOUL : ParticleTypes.SOUL, true,
                    x, y, z, Math.cos(a) * 0.08, h, Math.sin(a) * 0.08);
        }

        // Cold starlight: slow end-rod motes on a jittered sphere, lingering after the shells fade
        for (int i = 0; i < 18; i++) {
            double u = rand.nextDouble() * 2.0 - 1.0;
            double a = rand.nextDouble() * Math.PI * 2.0;
            double r = Math.sqrt(1.0 - u * u);
            double speed = 0.12 + rand.nextDouble() * 0.06;
            level.addAlwaysVisibleParticle(ParticleTypes.END_ROD, true, x, y, z,
                    r * Math.cos(a) * speed, u * speed, r * Math.sin(a) * speed);
        }
    }

    /**
     * Even ring of soul flames with exact directional velocity. The ring lies in the XZ plane,
     * then is tilted by {@code tilt} around a horizontal axis at angle {@code tiltYaw}.
     */
    private void spawnFlameRing(double x, double y, double z, int points, double speed, double tilt, double tiltYaw) {
        Level level = level();
        double cosT = Math.cos(tilt), sinT = Math.sin(tilt);
        double axX = Math.cos(tiltYaw), axZ = Math.sin(tiltYaw); // tilt axis (horizontal unit vector)
        for (int i = 0; i < points; i++) {
            double a = (Math.PI * 2.0 * i) / points;
            double vx = Math.cos(a), vz = Math.sin(a);
            // Rodrigues rotation of (vx, 0, vz) around (axX, 0, axZ) by tilt
            // v' = v·cosT + (k×v)·sinT + k(k·v)(1-cosT), with k = (axX, 0, axZ), v = (vx, 0, vz)
            double along = vx * axX + vz * axZ;
            double dx = vx * cosT + axX * along * (1.0 - cosT);
            double dz = vz * cosT + axZ * along * (1.0 - cosT);
            double dy = (axZ * vx - axX * vz) * sinT;
            level.addAlwaysVisibleParticle(ParticleTypes.SOUL_FIRE_FLAME, true,
                    x + dx * 0.4, y + dy * 0.4, z + dz * 0.4,
                    dx * speed, dy * speed, dz * speed);
        }
    }

    /** Small rising soul-flame crowns above revealed hostiles (client-tracked mobs, capped). */
    private void markRevealedHostiles() {
        Level level = level();
        Vec3 center = position();
        List<LivingEntity> hostiles = new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class, scanBox(),
                e -> e.isAlive() && e instanceof Enemy));
        if (hostiles.size() > MAX_MARKED_MOB_FX) {
            hostiles.sort((a, b) -> Double.compare(a.distanceToSqr(center), b.distanceToSqr(center)));
        }
        int count = Math.min(hostiles.size(), MAX_MARKED_MOB_FX);
        for (int i = 0; i < count; i++) {
            LivingEntity mob = hostiles.get(i);
            double topY = mob.getY() + mob.getBbHeight() + 0.35;
            for (int k = 0; k < 3; k++) {
                double a = (Math.PI * 2.0 * k) / 3.0 + random.nextDouble() * 0.6;
                level.addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                        mob.getX() + Math.cos(a) * 0.22, topY, mob.getZ() + Math.sin(a) * 0.22,
                        0.0, 0.03 + random.nextDouble() * 0.02, 0.0);
            }
            if (random.nextBoolean()) {
                level.addParticle(ParticleTypes.SOUL, mob.getX(), topY + 0.15, mob.getZ(),
                        0.0, 0.035, 0.0);
            }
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
