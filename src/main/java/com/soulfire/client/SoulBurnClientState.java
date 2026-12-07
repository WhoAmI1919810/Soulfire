package com.soulfire.client;

import com.soulfire.SoulfireMod;
import com.soulfire.registry.ModMobEffects;
import com.soulfire.soul.SoulBurnHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.joml.Vector3f;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-side synced cache for:
 * 1) Stackable Soul Burn (魂燃, MobEffect) -> clean, airy, non-obstructive orbiting blue particles scaling with level.
 * 2) Soul Fire ignition & Soul TNT -> animated blue Soul Fire flames (rendered via mixins) + rising cyan embers.
 * 3) Soul Arrows -> luminous cyan flight trail.
 */
@EventBusSubscriber(modid = SoulfireMod.MOD_ID, value = Dist.CLIENT)
public final class SoulBurnClientState {
    private static final DustParticleOptions SOUL_BURN_BLUE_DUST = new DustParticleOptions(
            new Vector3f(0.18F, 0.86F, 1.00F),
            0.90F
    );
    private static final DustColorTransitionOptions STACKED_CYAN_TO_VIOLET = new DustColorTransitionOptions(
            new Vector3f(0.24F, 0.92F, 1.00F),
            new Vector3f(0.61F, 0.26F, 0.91F),
            1.02F
    );
    private static final DustColorTransitionOptions SOUL_SAND_LOCK_DUST = new DustColorTransitionOptions(
            new Vector3f(0.61F, 0.26F, 0.91F),
            new Vector3f(0.11F, 0.71F, 0.84F),
            1.05F
    );

    private static final class SoulEntityState {
        int soulFireTicks;
        int soulBurnLevel;
        boolean reinforced;
        boolean soulTnt;
        int clientAge;

        SoulEntityState(int soulFireTicks, int soulBurnLevel, boolean reinforced, boolean soulTnt) {
            this.soulFireTicks = Math.max(0, soulFireTicks);
            this.soulBurnLevel = Math.max(0, soulBurnLevel);
            this.reinforced = reinforced;
            this.soulTnt = soulTnt;
            this.clientAge = 0;
        }
    }

    private static final Map<Integer, SoulEntityState> ENTITY_STATES = new ConcurrentHashMap<>();
    private static final Map<Integer, Boolean> SOUL_ARROWS = new ConcurrentHashMap<>();

    public static void update(int entityId, int soulFireTicks, int soulBurnLevel,
                              boolean soulArrow, boolean reinforced, boolean soulTnt) {
        SoulEntityState prev = ENTITY_STATES.get(entityId);
        int prevBurnLevel = prev != null ? prev.soulBurnLevel : 0;
        boolean wasOnSoulFire = prev != null && (prev.soulFireTicks > 0 || prev.soulTnt);

        if (soulFireTicks > 0 || soulBurnLevel > 0 || soulTnt) {
            if (prev == null) {
                ENTITY_STATES.put(entityId, new SoulEntityState(soulFireTicks, soulBurnLevel, reinforced, soulTnt));
            } else {
                prev.soulFireTicks = Math.max(0, soulFireTicks);
                prev.soulBurnLevel = Math.max(0, soulBurnLevel);
                prev.reinforced = reinforced;
                prev.soulTnt = soulTnt;
            }
            if (soulBurnLevel > prevBurnLevel) {
                spawnSoulBurnPop(entityId, soulBurnLevel);
            } else if ((soulFireTicks > 0 || soulTnt) && !wasOnSoulFire) {
                spawnSoulFirePop(entityId, reinforced);
            }
        } else {
            ENTITY_STATES.remove(entityId);
        }

        if (soulArrow) {
            SOUL_ARROWS.put(entityId, true);
        } else {
            SOUL_ARROWS.remove(entityId);
        }
    }

    /** Returns 1-based Soul Burn level (0 if not afflicted). */
    public static int getSoulBurnLevel(Entity entity) {
        SoulEntityState st = ENTITY_STATES.get(entity.getId());
        if (st != null && st.soulBurnLevel > 0) return st.soulBurnLevel;
        if (entity instanceof LivingEntity living) {
            MobEffectInstance eff = living.getEffect(ModMobEffects.SOUL_BURN);
            if (eff != null) return eff.getAmplifier() + 1;
        }
        return 0;
    }

    /** True if the entity has the {@code soulfire:soul_burn} status effect (orbiting blue particles). */
    public static boolean hasSoulBurn(Entity entity) {
        return getSoulBurnLevel(entity) > 0;
    }

    /** True if the entity is ignited with blue Soul Fire flames (or is a primed Soul TNT). */
    public static boolean isOnSoulFire(Entity entity) {
        SoulEntityState st = ENTITY_STATES.get(entity.getId());
        return st != null && (st.soulFireTicks > 0 || st.soulTnt);
    }

    public static boolean isSoulTnt(Entity entity) {
        SoulEntityState st = ENTITY_STATES.get(entity.getId());
        return st != null && st.soulTnt;
    }

    public static boolean isReinforced(Entity entity) {
        SoulEntityState st = ENTITY_STATES.get(entity.getId());
        return st != null && (st.reinforced || st.soulBurnLevel >= 2);
    }

    public static boolean isSoulArrow(Entity entity) {
        return SOUL_ARROWS.getOrDefault(entity.getId(), false);
    }

    private static void spawnSoulBurnPop(int entityId, int level) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel clientLevel = mc.level;
        if (clientLevel == null) return;
        Entity entity = clientLevel.getEntity(entityId);
        if (entity == null || !entity.isAlive()) return;
        if (entity == mc.player && mc.options.getCameraType().isFirstPerson()) return;

        RandomSource rand = clientLevel.random;
        double cx = entity.getX();
        double cy = entity.getY() + entity.getBbHeight() * 0.55;
        double cz = entity.getZ();
        double r = Math.max(0.55, entity.getBbWidth() * 0.78);

        boolean highStack = level >= 2;
        int count = Math.min(18, 8 + level * 2);
        for (int i = 0; i < count; i++) {
            double ang = (Math.PI * 2.0 * i) / count;
            clientLevel.addParticle(highStack ? STACKED_CYAN_TO_VIOLET : SOUL_BURN_BLUE_DUST,
                    cx + Math.cos(ang) * r,
                    cy + (rand.nextDouble() - 0.5) * entity.getBbHeight() * 0.35,
                    cz + Math.sin(ang) * r,
                    Math.cos(ang) * 0.03, 0.02, Math.sin(ang) * 0.03);
        }
        for (int i = 0; i < Math.min(8, 3 + level); i++) {
            double ang = rand.nextDouble() * Math.PI * 2.0;
            clientLevel.addParticle(ParticleTypes.GLOW,
                    cx + Math.cos(ang) * r,
                    cy + (rand.nextDouble() - 0.5) * entity.getBbHeight() * 0.4,
                    cz + Math.sin(ang) * r,
                    0.0, 0.03, 0.0);
        }
        float pitch = Math.min(2.0F, 1.25F + 0.08F * level);
        clientLevel.playLocalSound(cx, cy, cz, SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE,
                0.45F, pitch, false);
        if (level >= 2) {
            clientLevel.playLocalSound(cx, cy, cz, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE,
                    0.35F, Math.min(2.0F, 1.15F + 0.10F * level), false);
        }
    }

    private static void spawnSoulFirePop(int entityId, boolean reinforced) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel clientLevel = mc.level;
        if (clientLevel == null) return;
        Entity entity = clientLevel.getEntity(entityId);
        if (entity == null || !entity.isAlive()) return;
        if (entity == mc.player && mc.options.getCameraType().isFirstPerson()) return;

        RandomSource rand = clientLevel.random;
        double cx = entity.getX();
        double cy = entity.getY() + entity.getBbHeight() * 0.5;
        double cz = entity.getZ();
        double r = Math.max(0.35, entity.getBbWidth() * 0.55);

        int count = reinforced ? 12 : 8;
        for (int i = 0; i < count; i++) {
            double ang = (Math.PI * 2.0 * i) / count + rand.nextDouble() * 0.25;
            clientLevel.addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                    cx + Math.cos(ang) * r * 0.6,
                    cy + (rand.nextDouble() - 0.5) * entity.getBbHeight() * 0.4,
                    cz + Math.sin(ang) * r * 0.6,
                    Math.cos(ang) * 0.05, 0.04 + rand.nextDouble() * 0.04, Math.sin(ang) * 0.05);
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (mc.isPaused()) return;

        Iterator<Map.Entry<Integer, SoulEntityState>> it = ENTITY_STATES.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, SoulEntityState> entry = it.next();
            SoulEntityState st = entry.getValue();
            if (st.soulFireTicks > 0) {
                st.soulFireTicks--;
            }
            st.clientAge++;

            if (st.soulFireTicks <= 0 && st.soulBurnLevel <= 0 && !st.soulTnt) {
                it.remove();
                continue;
            }
            if (level == null) continue;
            Entity entity = level.getEntity(entry.getKey());
            if (entity == null || !entity.isAlive()) {
                if (entity == null && st.clientAge > 40) {
                    it.remove();
                }
                continue;
            }

            boolean isFirstPersonSelf = entity == mc.player && mc.options.getCameraType().isFirstPerson();
            if (isFirstPersonSelf) continue;

            RandomSource rand = level.random;
            double w = Math.max(0.45, entity.getBbWidth());
            double h = Math.max(0.6, entity.getBbHeight());

            // A) Stackable Soul Burn status effect: clean, non-obstructive orbiting blue particles scaling cleanly with level
            if (st.soulBurnLevel > 0) {
                int lvl = st.soulBurnLevel;
                double orbitR = Math.max(0.54, w * 0.78);
                if (st.clientAge % 2 == 0) {
                    int arms = Math.min(4, 1 + (lvl + 1) / 2); // Lv1-2 -> 2 arms, Lv3-4 -> 3 arms, Lv5+ -> 4 arms
                    double speed = 0.22 + Math.min(0.16, 0.025 * (lvl - 1));
                    double baseAngle = entity.tickCount * speed;
                    for (int arm = 0; arm < arms; arm++) {
                        double ang = baseAngle + (Math.PI * 2.0 * arm) / arms;
                        double yPhase = 0.5 + 0.5 * Math.sin(entity.tickCount * 0.14 + arm * (Math.PI * 2.0 / arms));
                        double py = entity.getY() + h * (0.25 + 0.54 * yPhase);
                        boolean useVioletAccent = lvl >= 2 && (arm % 2 == 1 || lvl >= 4);
                        level.addParticle(useVioletAccent ? STACKED_CYAN_TO_VIOLET : SOUL_BURN_BLUE_DUST,
                                entity.getX() + Math.cos(ang) * orbitR,
                                py,
                                entity.getZ() + Math.sin(ang) * orbitR,
                                0.0, 0.012, 0.0);
                    }
                }

                // Crisp aqua glow sparkles drifting softly around the perimeter
                if (st.clientAge % 4 == 0) {
                    double ang = rand.nextDouble() * Math.PI * 2.0;
                    double rad = Math.max(0.56, w * (0.72 + rand.nextDouble() * 0.20));
                    level.addParticle(ParticleTypes.GLOW,
                            entity.getX() + Math.cos(ang) * rad,
                            entity.getY() + h * (0.20 + rand.nextDouble() * 0.72),
                            entity.getZ() + Math.sin(ang) * rad,
                            (rand.nextDouble() - 0.5) * 0.015,
                            0.02 + rand.nextDouble() * 0.02,
                            (rand.nextDouble() - 0.5) * 0.015);
                }

                // Gentle rising soul wisp above silhouette
                int wispInterval = lvl >= 3 ? 8 : 12;
                if (st.clientAge % wispInterval == 0) {
                    level.addParticle(lvl >= 3 ? ParticleTypes.SCULK_SOUL : ParticleTypes.SOUL,
                            entity.getX() + (rand.nextDouble() - 0.5) * w * 0.6,
                            entity.getY() + h + 0.06,
                            entity.getZ() + (rand.nextDouble() - 0.5) * w * 0.6,
                            (rand.nextDouble() - 0.5) * 0.012,
                            0.045 + rand.nextDouble() * 0.02,
                            (rand.nextDouble() - 0.5) * 0.012);
                }

                // Terrain synergy cues
                if (st.clientAge % 6 == 0) {
                    if (SoulBurnHelper.isStandingOnSoulSand(entity)) {
                        double ang = rand.nextDouble() * Math.PI * 2.0;
                        level.addParticle(SOUL_SAND_LOCK_DUST,
                                entity.getX() + Math.cos(ang) * w * 0.72,
                                entity.getY() + 0.12,
                                entity.getZ() + Math.sin(ang) * w * 0.72,
                                0.0, 0.01, 0.0);
                    } else if (SoulBurnHelper.isStandingOnSoulSoil(entity)) {
                        double ang = rand.nextDouble() * Math.PI * 2.0;
                        level.addParticle(ParticleTypes.ELECTRIC_SPARK,
                                entity.getX() + Math.cos(ang) * w * 0.75,
                                entity.getY() + 0.15,
                                entity.getZ() + Math.sin(ang) * w * 0.75,
                                0.0, 0.08, 0.0);
                    }
                }
            }

            // B) Soul Fire ignition (or Soul TNT): rising blue Soul Fire embers
            if (st.soulFireTicks > 0 || st.soulTnt) {
                if (st.clientAge % 3 == 0) {
                    int embers = st.reinforced ? 2 : 1;
                    for (int i = 0; i < embers; i++) {
                        double ang = rand.nextDouble() * Math.PI * 2.0;
                        double rad = w * (0.35 + rand.nextDouble() * 0.25);
                        level.addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                                entity.getX() + Math.cos(ang) * rad,
                                entity.getY() + rand.nextDouble() * h * 0.72,
                                entity.getZ() + Math.sin(ang) * rad,
                                Math.cos(ang) * 0.01,
                                0.04 + rand.nextDouble() * 0.035,
                                Math.sin(ang) * 0.01);
                    }
                }
            }
        }

        // 2. Flying Soul Arrow cyan trails
        if (level != null && !SOUL_ARROWS.isEmpty()) {
            Iterator<Integer> ait = SOUL_ARROWS.keySet().iterator();
            while (ait.hasNext()) {
                int id = ait.next();
                Entity e = level.getEntity(id);
                if (e == null || !e.isAlive()) {
                    ait.remove();
                    continue;
                }
                if (e instanceof AbstractArrow arrow && arrow.onGround()) {
                    continue;
                }
                level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, e.getX(), e.getY(), e.getZ(), 0, 0.005, 0);
                if (e.tickCount % 2 == 0) {
                    level.addParticle(SOUL_BURN_BLUE_DUST, e.getX(), e.getY(), e.getZ(), 0, 0, 0);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ENTITY_STATES.clear();
        SOUL_ARROWS.clear();
    }

    private SoulBurnClientState() {}
}
