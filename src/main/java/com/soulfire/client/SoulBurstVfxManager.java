package com.soulfire.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.soulfire.SoulfireMod;
import com.soulfire.network.SoulBurstVfxPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * High-impact client-side 3D VFX renderer & particle choreographer for Soul Burst (魂焰迸裂),
 * Soul Fireball impacts, Soul Blaze shield shatters, and Cindered Skeleton purifications!
 *
 * Renders:
 *  1) Expanding horizontal primary + tilted secondary 3D shockwave rings (exact gameplay AoE radius!)
 *  2) Expanding translucent volumetric cyan-violet energy dome shell
 *  3) Blazing inner white-cyan core flash sphere
 *  4) Skyward scrolling vertical Soul Fire pillar beam
 *  5) Jagged chain-contagion Soul Lightning arcs snapping into every splashed neighbor
 *  6) Snappy distance-damped micro camera shake for visceral burst punch
 */
@EventBusSubscriber(modid = SoulfireMod.MOD_ID, value = Dist.CLIENT)
public final class SoulBurstVfxManager {
    private static final ResourceLocation BEAM_TEX =
            ResourceLocation.withDefaultNamespace("textures/entity/beacon_beam.png");

    private static final DustColorTransitionOptions BURST_DUST = new DustColorTransitionOptions(
            new Vector3f(0.32F, 0.96F, 1.00F),
            new Vector3f(0.61F, 0.26F, 0.91F),
            1.65F
    );
    private static final DustColorTransitionOptions SUPER_BURST_DUST = new DustColorTransitionOptions(
            new Vector3f(0.84F, 1.00F, 1.00F),
            new Vector3f(0.75F, 0.30F, 0.98F),
            2.10F
    );

    private static final class ActiveBurst {
        final double x, y, z;
        final float maxRadius;
        final byte style;
        final int maxAge;
        final List<Vec3> arcTargets;
        final long seed;
        int age = 0;

        ActiveBurst(double x, double y, double z, float maxRadius, byte style, List<Vec3> arcTargets) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.maxRadius = Math.max(1.2F, maxRadius);
            this.style = style;
            this.maxAge = switch (style) {
                case SoulBurstVfxPayload.STYLE_SUPER_BURST -> 20;
                case SoulBurstVfxPayload.STYLE_BURST -> 16;
                case SoulBurstVfxPayload.STYLE_SHATTER -> 13;
                case SoulBurstVfxPayload.STYLE_LANTERN_VOLLEY -> 11;
                case SoulBurstVfxPayload.STYLE_BOSS_SIGIL_WARN -> 24;
                case SoulBurstVfxPayload.STYLE_BOSS_SIGIL_ERUPT -> 16;
                case SoulBurstVfxPayload.STYLE_BOSS_STEP_PREVIEW -> 16;
                case SoulBurstVfxPayload.STYLE_PURPLE_NOVA -> 22;
                case SoulBurstVfxPayload.STYLE_BOSS_SCYTHE -> 12;
                default -> 10;
            };
            this.arcTargets = arcTargets != null ? new ArrayList<>(arcTargets) : List.of();
            this.seed = Double.doubleToLongBits(x * 31.0 + y * 17.0 + z) ^ System.nanoTime();
        }
    }

    private static final List<ActiveBurst> ACTIVE_BURSTS = new CopyOnWriteArrayList<>();
    private static float cameraShakeTrauma = 0.0F;
    private static float shakePhase = 0.0F;

    public static void spawnBurst(double x, double y, double z, float radius, byte style, List<Vec3> arcTargets) {
        if (ACTIVE_BURSTS.size() >= 32) {
            ACTIVE_BURSTS.remove(0);
        }
        ACTIVE_BURSTS.add(new ActiveBurst(x, y, z, radius, style, arcTargets));

        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;

        // 1. Add distance-damped micro camera punch for Soul Bursts, Shatters & Purple Novas
        if (mc.player != null
                && (style == SoulBurstVfxPayload.STYLE_SUPER_BURST
                || style == SoulBurstVfxPayload.STYLE_BURST
                || style == SoulBurstVfxPayload.STYLE_SHATTER
                || style == SoulBurstVfxPayload.STYLE_PURPLE_NOVA)) {
            double dist = mc.player.position().distanceTo(new Vec3(x, y, z));
            double maxShakeDist = (style == SoulBurstVfxPayload.STYLE_SUPER_BURST || style == SoulBurstVfxPayload.STYLE_PURPLE_NOVA) ? 28.0 : 18.0;
            if (dist < maxShakeDist) {
                float falloff = (float) Math.pow(1.0 - (dist / maxShakeDist), 1.6);
                float strength = switch (style) {
                    case SoulBurstVfxPayload.STYLE_SUPER_BURST, SoulBurstVfxPayload.STYLE_PURPLE_NOVA -> 1.00F;
                    case SoulBurstVfxPayload.STYLE_BURST -> 0.72F;
                    default -> 0.45F;
                };
                cameraShakeTrauma = Math.min(1.0F, cameraShakeTrauma + strength * falloff);
            }
        }

        // 2. Spawn high-impact layered directional particles on the client!
        spawnClientParticles(level, x, y, z, radius, style, arcTargets);
    }

    private static void spawnClientParticles(ClientLevel level, double x, double y, double z,
                                             float radius, byte style, List<Vec3> arcTargets) {
        RandomSource rand = level.random;
        boolean isSuper = style == SoulBurstVfxPayload.STYLE_SUPER_BURST;
        boolean isMainBurst = isSuper || style == SoulBurstVfxPayload.STYLE_BURST;
        boolean isShatter = style == SoulBurstVfxPayload.STYLE_SHATTER;
        boolean isLanternVolley = style == SoulBurstVfxPayload.STYLE_LANTERN_VOLLEY;

        if (style == SoulBurstVfxPayload.STYLE_BOSS_SIGIL_WARN) {
            if (arcTargets != null) {
                for (Vec3 p : arcTargets) {
                    for (int i = 0; i < 10; i++) {
                        double ang = (Math.PI * 2.0 * i) / 10.0;
                        level.addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                                p.x + Math.cos(ang) * radius * 0.85, p.y + 0.08, p.z + Math.sin(ang) * radius * 0.85,
                                0, 0.02, 0);
                    }
                }
            }
            return;
        }
        if (style == SoulBurstVfxPayload.STYLE_BOSS_SIGIL_ERUPT) {
            if (arcTargets != null) {
                for (Vec3 p : arcTargets) {
                    for (int i = 0; i < 20; i++) {
                        double ang = rand.nextDouble() * Math.PI * 2.0;
                        double r = rand.nextDouble() * radius * 0.75;
                        level.addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                                p.x + Math.cos(ang) * r, p.y + 0.15, p.z + Math.sin(ang) * r,
                                0, 0.18 + rand.nextDouble() * 0.18, 0);
                    }
                }
            }
            return;
        }
        if (style == SoulBurstVfxPayload.STYLE_BOSS_STEP_PREVIEW) {
            for (int i = 0; i < 16; i++) {
                double ang = (Math.PI * 2.0 * i) / 16.0;
                level.addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                        x + Math.cos(ang) * 0.9, y + 0.1, z + Math.sin(ang) * 0.9,
                        0, 0.12, 0);
            }
            return;
        }
        if (style == SoulBurstVfxPayload.STYLE_BOSS_SCYTHE) {
            if (arcTargets != null) {
                for (Vec3 p : arcTargets) {
                    for (int i = 0; i < 12; i++) {
                        level.addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                                p.x + (rand.nextDouble() - 0.5) * 0.9,
                                p.y + (rand.nextDouble() - 0.5) * 0.4,
                                p.z + (rand.nextDouble() - 0.5) * 0.9,
                                0, 0.05, 0);
                    }
                }
            }
            return;
        }
        if (style == SoulBurstVfxPayload.STYLE_PURPLE_NOVA) {
            level.addParticle(ParticleTypes.FLASH, x, y + 0.2, z, 0, 0, 0);
            for (int i = 0; i < 56; i++) {
                double ang = (Math.PI * 2.0 * i) / 56.0;
                double spd = 0.48 * (0.75 + rand.nextDouble() * 0.45);
                level.addParticle(i % 2 == 0 ? ParticleTypes.WITCH : ParticleTypes.REVERSE_PORTAL,
                        x + Math.cos(ang) * 0.4, y, z + Math.sin(ang) * 0.4,
                        Math.cos(ang) * spd, (rand.nextDouble() - 0.2) * 0.16, Math.sin(ang) * spd);
            }
            return;
        }

        if (isLanternVolley) {
            // Crisp launch flash around hovering lantern + curved comet trail particles toward targets!
            for (int i = 0; i < 12; i++) {
                double ang = (Math.PI * 2.0 * i) / 12.0;
                level.addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                        x + Math.cos(ang) * 0.25, y, z + Math.sin(ang) * 0.25,
                        Math.cos(ang) * 0.10, 0.03, Math.sin(ang) * 0.10);
            }
            if (arcTargets != null) {
                for (int idx = 0; idx < arcTargets.size(); idx++) {
                    Vec3 t = arcTargets.get(idx);
                    Vec3 delta = t.subtract(x, y, z);
                    Vec3 side = delta.horizontalDistanceSqr() > 1e-4
                            ? new Vec3(-delta.z, 0, delta.x).normalize()
                            : new Vec3(1, 0, 0);
                    double curveSign = (idx % 2 == 0) ? 1.0 : -1.0;
                    double lateral = Math.min(2.2, delta.length() * 0.14) * curveSign;
                    double archH = Math.min(3.0, 0.8 + delta.length() * 0.12);
                    int dots = Math.min(18, Math.max(6, (int) (delta.length() * 0.9)));
                    for (int s = 1; s < dots; s++) {
                        double u = (double) s / dots;
                        double bell = Math.sin(u * Math.PI);
                        Vec3 p = new Vec3(x, y, z).add(delta.scale(u)).add(side.scale(lateral * bell)).add(0, archH * bell, 0);
                        level.addParticle(s % 2 == 0 ? ParticleTypes.SOUL_FIRE_FLAME : BURST_DUST,
                                p.x, p.y, p.z, 0, 0.015, 0);
                    }
                    // Impact sparks at victim
                    for (int k = 0; k < 8; k++) {
                        double ang = rand.nextDouble() * Math.PI * 2.0;
                        level.addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                                t.x, t.y, t.z, Math.cos(ang) * 0.11, 0.05 + rand.nextDouble() * 0.06, Math.sin(ang) * 0.11);
                    }
                    level.addParticle(ParticleTypes.SCULK_CHARGE_POP, t.x, t.y + 0.1, t.z, 0, 0.04, 0);
                }
            }
            return;
        }

        // Center luminous flash + crisp wind burst puff
        if (isMainBurst || isShatter) {
            level.addParticle(ParticleTypes.FLASH, x, y + 0.15, z, 0, 0, 0);
        }
        if (isMainBurst) {
            level.addParticle(ParticleTypes.GUST, x, y + 0.1, z, 0, 0.02, 0);
        }

        // Expanding radial ring of high-speed cyan soul flames
        int ringCount = isSuper ? 56 : (isMainBurst ? 38 : 22);
        double ringSpeed = isSuper ? 0.42 : (isMainBurst ? 0.30 : 0.18);
        for (int i = 0; i < ringCount; i++) {
            double ang = (Math.PI * 2.0 * i) / ringCount + (rand.nextDouble() - 0.5) * 0.12;
            double spd = ringSpeed * (0.78 + rand.nextDouble() * 0.45);
            double vy = (rand.nextDouble() - 0.25) * 0.14;
            level.addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                    x + Math.cos(ang) * 0.25, y, z + Math.sin(ang) * 0.25,
                    Math.cos(ang) * spd, vy, Math.sin(ang) * spd);
        }

        // Cyan -> Weeping-Violet color-shifting ember fountain
        int dustCount = isSuper ? 44 : (isMainBurst ? 28 : 14);
        DustColorTransitionOptions dust = isSuper ? SUPER_BURST_DUST : BURST_DUST;
        for (int i = 0; i < dustCount; i++) {
            double ang = rand.nextDouble() * Math.PI * 2.0;
            double dist = rand.nextDouble() * radius * 0.65;
            double py = y + (rand.nextDouble() - 0.2) * (isSuper ? 2.4 : 1.5);
            level.addParticle(dust,
                    x + Math.cos(ang) * dist, py, z + Math.sin(ang) * dist,
                    Math.cos(ang) * 0.08, 0.08 + rand.nextDouble() * 0.12, Math.sin(ang) * 0.08);
        }

        // Crackling electric sparks + sculk charge pops
        int sparkCount = isSuper ? 36 : (isMainBurst ? 24 : 14);
        for (int i = 0; i < sparkCount; i++) {
            double theta = rand.nextDouble() * Math.PI * 2.0;
            double phi = (rand.nextDouble() - 0.35) * Math.PI * 0.65;
            double spd = (isSuper ? 0.48 : 0.34) * (0.6 + rand.nextDouble() * 0.6);
            level.addParticle(i % 3 == 0 ? ParticleTypes.SCULK_CHARGE_POP : ParticleTypes.ELECTRIC_SPARK,
                    x, y + 0.1, z,
                    Math.cos(theta) * Math.cos(phi) * spd,
                    Math.sin(phi) * spd + 0.08,
                    Math.sin(theta) * Math.cos(phi) * spd);
        }

        // Rising spirit plume along vertical pillar
        int soulCount = isSuper ? 22 : (isMainBurst ? 14 : 8);
        for (int i = 0; i < soulCount; i++) {
            double ang = rand.nextDouble() * Math.PI * 2.0;
            double rad = rand.nextDouble() * (isSuper ? 1.1 : 0.75);
            level.addParticle(i % 2 == 0 ? ParticleTypes.SOUL : ParticleTypes.SCULK_SOUL,
                    x + Math.cos(ang) * rad, y + rand.nextDouble() * 1.4, z + Math.sin(ang) * rad,
                    Math.cos(ang) * 0.03, 0.14 + rand.nextDouble() * 0.16, Math.sin(ang) * 0.03);
        }

        // Ominous blue soulfire bonus plume on Soul Soil / Reinforced Super Bursts!
        if (isSuper) {
            for (int i = 0; i < 20; i++) {
                double ang = (Math.PI * 2.0 * i) / 20.0;
                level.addParticle(ParticleTypes.TRIAL_SPAWNER_DETECTED_PLAYER_OMINOUS,
                        x + Math.cos(ang) * (radius * 0.45), y + 0.15, z + Math.sin(ang) * (radius * 0.45),
                        Math.cos(ang) * 0.05, 0.12 + rand.nextDouble() * 0.1, Math.sin(ang) * 0.05);
            }
        }

        // Contagion impact sparks right at every neighbor struck by Soul Arcs!
        if (arcTargets != null) {
            for (Vec3 target : arcTargets) {
                for (int i = 0; i < 8; i++) {
                    double ang = rand.nextDouble() * Math.PI * 2.0;
                    level.addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                            target.x, target.y, target.z,
                            Math.cos(ang) * 0.12, 0.06 + rand.nextDouble() * 0.08, Math.sin(ang) * 0.12);
                }
                level.addParticle(ParticleTypes.SCULK_CHARGE_POP, target.x, target.y + 0.1, target.z, 0, 0.05, 0);
            }
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (Minecraft.getInstance().isPaused()) return;

        Iterator<ActiveBurst> it = ACTIVE_BURSTS.iterator();
        while (it.hasNext()) {
            ActiveBurst b = it.next();
            b.age++;
            if (b.age >= b.maxAge) {
                ACTIVE_BURSTS.remove(b);
            }
        }

        if (cameraShakeTrauma > 0.0F) {
            cameraShakeTrauma = Math.max(0.0F, cameraShakeTrauma - 0.14F);
            shakePhase += 1.9F;
        }
    }

    @SubscribeEvent
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (cameraShakeTrauma <= 0.001F) return;
        float intensity = cameraShakeTrauma * cameraShakeTrauma;
        float t = shakePhase + (float) event.getPartialTick() * 1.9F;
        float yawOffset = (float) Math.sin(t * 7.3F) * 1.65F * intensity;
        float pitchOffset = (float) Math.cos(t * 9.1F) * 1.35F * intensity;
        float rollOffset = (float) Math.sin(t * 11.7F) * 1.85F * intensity;
        event.setYaw(event.getYaw() + yawOffset);
        event.setPitch(event.getPitch() + pitchOffset);
        event.setRoll(event.getRoll() + rollOffset);
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        if (ACTIVE_BURSTS.isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        PoseStack poseStack = event.getPoseStack();
        Vec3 cam = event.getCamera().getPosition();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();

        poseStack.pushPose();
        poseStack.translate(-cam.x, -cam.y, -cam.z);

        for (ActiveBurst burst : ACTIVE_BURSTS) {
            renderBurst3D(burst, partialTick, poseStack, buffers);
        }

        poseStack.popPose();
        buffers.endBatch(RenderType.entityTranslucentEmissive(BEAM_TEX));
        buffers.endBatch(RenderType.beaconBeam(BEAM_TEX, true));
        buffers.endBatch(RenderType.lightning());
    }

    private static void renderBurst3D(ActiveBurst b, float partialTick, PoseStack poseStack,
                                      MultiBufferSource buffers) {
        float progress = Mth.clamp((b.age + partialTick) / (float) b.maxAge, 0.0F, 1.0F);
        float easeOut = 1.0F - (float) Math.pow(1.0F - progress, 3.0);
        float fade = (float) Math.pow(1.0F - progress, 1.35);
        boolean isSuper = b.style == SoulBurstVfxPayload.STYLE_SUPER_BURST;
        boolean isMain = isSuper || b.style == SoulBurstVfxPayload.STYLE_BURST;
        boolean isShatter = b.style == SoulBurstVfxPayload.STYLE_SHATTER;
        boolean isLanternVolley = b.style == SoulBurstVfxPayload.STYLE_LANTERN_VOLLEY;

        poseStack.pushPose();
        poseStack.translate(b.x, b.y, b.z);

        // IMPORTANT (MC 1.21.1 BufferSource): Never interleave two VertexConsumers from different RenderTypes!
        // Group strictly into sequential per-RenderType passes so shared BufferBuilders are never invalidated mid-draw.

        if (b.style == SoulBurstVfxPayload.STYLE_BOSS_SIGIL_WARN) {
            // Glowing cyan ground rune rings pulsing cleanly over 1.2s warning window
            VertexConsumer emissive = buffers.getBuffer(RenderType.entityTranslucentEmissive(BEAM_TEX));
            float ringR = Mth.lerp(easeOut, 0.35F, b.maxRadius);
            int alpha = (int) Mth.lerp(progress, 145.0F, 240.0F);
            for (Vec3 p : b.arcTargets) {
                poseStack.pushPose();
                poseStack.translate(p.x - b.x, p.y - b.y + 0.06, p.z - b.z);
                drawShockwaveRing(poseStack.last(), emissive, 0.0F, Math.max(0.05F, ringR - 0.25F), ringR, 24,
                        18, 201, 238, alpha / 3, 73, 240, 255, alpha, -progress * 2.0F);
                drawShockwaveRing(poseStack.last(), emissive, 0.02F, Math.max(0.05F, ringR * 0.45F), ringR * 0.6F, 18,
                        73, 240, 255, alpha / 2, 214, 255, 255, alpha, progress * 3.0F);
                poseStack.popPose();
            }
            poseStack.popPose();
            return;
        }

        if (b.style == SoulBurstVfxPayload.STYLE_BOSS_SIGIL_ERUPT) {
            VertexConsumer beam = buffers.getBuffer(RenderType.beaconBeam(BEAM_TEX, true));
            float h = 5.4F * Mth.clamp(easeOut * 1.4F, 0.3F, 1.0F);
            float rad = Mth.lerp(progress, b.maxRadius * 0.62F, 0.08F);
            int alpha = (int) (235.0F * fade);
            for (Vec3 p : b.arcTargets) {
                poseStack.pushPose();
                poseStack.translate(p.x - b.x, p.y - b.y, p.z - b.z);
                drawVerticalPillar(poseStack.last(), beam, 0.0F, h, rad,
                        18, 201, 238, 73, 240, 255, alpha, -progress * 4.5F);
                drawVerticalPillar(poseStack.last(), beam, 0.0F, h * 1.12F, rad * 0.48F,
                        214, 255, 255, 73, 240, 255, alpha, -progress * 6.0F);
                poseStack.popPose();
            }
            poseStack.popPose();
            return;
        }

        if (b.style == SoulBurstVfxPayload.STYLE_BOSS_STEP_PREVIEW) {
            VertexConsumer emissive = buffers.getBuffer(RenderType.entityTranslucentEmissive(BEAM_TEX));
            float r = Mth.lerp(progress, 1.35F, 0.55F);
            drawShockwaveRing(poseStack.last(), emissive, 0.06F, Math.max(0.05F, r - 0.22F), r, 22,
                    18, 201, 238, 50, 73, 240, 255, 220, -progress * 2.5F);
            VertexConsumer beam = buffers.getBuffer(RenderType.beaconBeam(BEAM_TEX, true));
            drawVerticalPillar(poseStack.last(), beam, 0.0F, 4.2F, Mth.lerp(progress, 0.65F, 0.25F),
                    73, 240, 255, 18, 201, 238, 175, -progress * 3.5F);
            poseStack.popPose();
            return;
        }

        if (b.style == SoulBurstVfxPayload.STYLE_BOSS_SCYTHE) {
            VertexConsumer additive = buffers.getBuffer(RenderType.lightning());
            int a = (int) (235.0F * fade);
            if (b.arcTargets.size() >= 2) {
                for (int i = 0; i < b.arcTargets.size() - 1; i++) {
                    Vec3 p0 = b.arcTargets.get(i).subtract(b.x, b.y, b.z);
                    Vec3 p1 = b.arcTargets.get(i + 1).subtract(b.x, b.y, b.z);
                    addDoubleSidedQuad(poseStack.last(), additive, p0, p1, new Vec3(0, 0.24 * fade, 0),
                            73, 240, 255, 214, 255, 255, a);
                }
            }
            poseStack.popPose();
            return;
        }

        if (b.style == SoulBurstVfxPayload.STYLE_PURPLE_NOVA) {
            // Unmistakable hostile dark crying-obsidian violet / magenta (#B84BFF -> #E63E86) Giant Lantern blast!
            float outerR = Mth.lerp(easeOut, 0.6F, b.maxRadius);
            float thickness = Mth.lerp(progress, 1.6F, 0.28F);
            float innerR = Math.max(0.1F, outerR - thickness);
            VertexConsumer emissive = buffers.getBuffer(RenderType.entityTranslucentEmissive(BEAM_TEX));
            int alpha = (int) (235.0F * fade);
            drawShockwaveRing(poseStack.last(), emissive, 0.1F, innerR, outerR, 36,
                    109, 34, 199, 0, 230, 62, 134, alpha, progress * 1.4F);
            drawEnergyDome(poseStack.last(), emissive, outerR * 0.72F, 18, 6,
                    184, 75, 255, (int) (135.0F * fade), progress);
            VertexConsumer additive = buffers.getBuffer(RenderType.lightning());
            drawAdditiveRing(poseStack.last(), additive, 0.14F, Math.max(0.1F, outerR - thickness * 0.35F), outerR, 36,
                    245, 214, 255, (int) (200.0F * fade));
            poseStack.popPose();
            return;
        }

        if (isLanternVolley) {
            // Pass 1 (emissive): Compact pulsing launch ring around the lantern
            float ringR = Mth.lerp(easeOut, 0.25F, b.maxRadius);
            VertexConsumer emissive = buffers.getBuffer(RenderType.entityTranslucentEmissive(BEAM_TEX));
            drawShockwaveRing(poseStack.last(), emissive, 0.0F, Math.max(0.05F, ringR - 0.35F), ringR, 20,
                    155, 66, 232, 0, 120, 248, 255, (int) (195.0F * fade), progress * 1.5F);

            // Pass 2 (additive lightning): Twin curving homing Soul Comets
            if (!b.arcTargets.isEmpty()) {
                VertexConsumer additive = buffers.getBuffer(RenderType.lightning());
                for (int idx = 0; idx < b.arcTargets.size(); idx++) {
                    Vec3 worldTarget = b.arcTargets.get(idx);
                    Vec3 rel = new Vec3(worldTarget.x - b.x, worldTarget.y - b.y, worldTarget.z - b.z);
                    float curveSign = (idx % 2 == 0) ? 1.0F : -1.0F;
                    drawHomingSoulComet(poseStack.last(), additive, rel, progress, curveSign);
                }
            }
            poseStack.popPose();
            return;
        }

        float outerR = Mth.lerp(easeOut, 0.35F, b.maxRadius);
        float thickness = Mth.lerp(progress, isSuper ? 0.95F : 0.72F, 0.16F);
        float innerR = Math.max(0.05F, outerR - thickness);
        float yRing = -0.25F + progress * 0.30F;

        // Pass 1 (emissive): Primary shockwave disk + secondary tilted ring + volumetric energy dome
        {
            VertexConsumer emissive = buffers.getBuffer(RenderType.entityTranslucentEmissive(BEAM_TEX));
            int leadR = (int) Mth.lerp(progress, 220, 73);
            int leadG = (int) Mth.lerp(progress, 255, 235);
            int leadB = 255;
            int trailR = isSuper ? 185 : 155;
            int trailG = isSuper ? 90 : 66;
            int trailB = 245;
            int ringAlpha = (int) (225.0F * fade);
            drawShockwaveRing(poseStack.last(), emissive, yRing, innerR, outerR, 28,
                    trailR, trailG, trailB, 0, leadR, leadG, leadB, ringAlpha, progress);

            if (isMain || isShatter) {
                poseStack.pushPose();
                poseStack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(isSuper ? 26.0F : 20.0F));
                poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(progress * 70.0F));
                float secOuter = outerR * (isSuper ? 1.12F : 1.04F);
                float secInner = Math.max(0.05F, secOuter - thickness * 0.65F);
                drawShockwaveRing(poseStack.last(), emissive, 0.0F, secInner, secOuter, 24,
                        90, 28, 165, 0, 155, 110, 255, (int) (175.0F * fade), progress * 1.4F);
                poseStack.popPose();

                float domeR = Mth.lerp(easeOut, 0.3F, b.maxRadius * 0.86F);
                int domeAlpha = (int) ((isSuper ? 125.0F : 95.0F) * (float) Math.pow(1.0F - progress, 1.55));
                if (domeAlpha > 4) {
                    drawEnergyDome(poseStack.last(), emissive, domeR, 14, 5,
                            isSuper ? 120 : 73, 240, 255, domeAlpha, progress);
                }
            }
        }

        // Pass 2 (beaconBeam): Skyward vertical Soul-Fire pillar beam
        if (isMain || isShatter) {
            VertexConsumer beamConsumer = buffers.getBuffer(RenderType.beaconBeam(BEAM_TEX, true));
            float pillarH = (isSuper ? 7.2F : (isMain ? 5.0F : 3.2F)) * Mth.clamp(easeOut * 1.35F, 0.25F, 1.0F);
            float pillarRad = Mth.lerp(progress, isSuper ? 0.72F : 0.52F, 0.06F);
            int beamAlpha = (int) (215.0F * fade);
            drawVerticalPillar(poseStack.last(), beamConsumer, -0.35F, pillarH, pillarRad,
                    73, 240, 255, 155, 66, 232, beamAlpha, -progress * 3.5F);
            drawVerticalPillar(poseStack.last(), beamConsumer, -0.35F, pillarH * 1.08F, pillarRad * 0.42F,
                    225, 255, 255, 110, 245, 255, (int) (240.0F * fade), -progress * 5.0F);
        }

        // Pass 3 (additive lightning): Core flash octahedron + bright leading rim + contagion lightning arcs
        {
            VertexConsumer additive = buffers.getBuffer(RenderType.lightning());
            if (progress < 0.45F) {
                float coreT = progress / 0.45F;
                float coreRad = Mth.lerp((float) Math.sin(coreT * Math.PI * 0.5), 0.25F, isSuper ? 1.75F : (isMain ? 1.35F : 0.85F));
                int coreAlpha = (int) (230.0F * (1.0F - coreT));
                drawGlowingOctahedron(poseStack.last(), additive, coreRad, 210, 255, 255, coreAlpha);
            }

            drawAdditiveRing(poseStack.last(), additive, yRing + 0.02F,
                    Math.max(0.08F, outerR - thickness * 0.35F), outerR, 28,
                    196, 255, 255, (int) (190.0F * fade));

            if (!b.arcTargets.isEmpty() && progress < 0.72F) {
                float arcFade = 1.0F - (progress / 0.72F);
                int arcAlpha = (int) (235.0F * arcFade);
                float arcWidth = Mth.lerp(arcFade, 0.03F, isSuper ? 0.13F : 0.10F);
                int jitterStep = (int) ((b.age + partialTick) * 1.5F);
                for (int idx = 0; idx < b.arcTargets.size(); idx++) {
                    Vec3 worldTarget = b.arcTargets.get(idx);
                    Vec3 rel = new Vec3(worldTarget.x - b.x, worldTarget.y - b.y, worldTarget.z - b.z);
                    drawSoulLightningArc(poseStack.last(), additive, rel, arcWidth, b.seed + idx * 997L + jitterStep * 31L,
                            160, 250, 255, 180, 95, 255, arcAlpha);
                }
            }
        }

        poseStack.popPose();
    }

    private static void drawShockwaveRing(PoseStack.Pose pose, VertexConsumer vc, float y,
                                          float innerR, float outerR, int segments,
                                          int ir, int ig, int ib, int ia,
                                          int or, int og, int ob, int oa, float vScroll) {
        if (oa <= 2) return;
        for (int i = 0; i < segments; i++) {
            float a0 = (float) (i * Math.PI * 2.0 / segments);
            float a1 = (float) ((i + 1) * Math.PI * 2.0 / segments);
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);

            vc.addVertex(pose, c0 * innerR, y, s0 * innerR).setColor(ir, ig, ib, ia).setUv(0, vScroll).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, c1 * innerR, y, s1 * innerR).setColor(ir, ig, ib, ia).setUv(1, vScroll).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, c1 * outerR, y, s1 * outerR).setColor(or, og, ob, oa).setUv(1, vScroll + 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, c0 * outerR, y, s0 * outerR).setColor(or, og, ob, oa).setUv(0, vScroll + 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        }
    }

    private static void drawAdditiveRing(PoseStack.Pose pose, VertexConsumer vc, float y,
                                         float innerR, float outerR, int segments,
                                         int r, int g, int b, int a) {
        if (a <= 2) return;
        for (int i = 0; i < segments; i++) {
            float a0 = (float) (i * Math.PI * 2.0 / segments);
            float a1 = (float) ((i + 1) * Math.PI * 2.0 / segments);
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);

            // Top face
            vc.addVertex(pose, c0 * innerR, y, s0 * innerR).setColor(r, g, b, 0);
            vc.addVertex(pose, c1 * innerR, y, s1 * innerR).setColor(r, g, b, 0);
            vc.addVertex(pose, c1 * outerR, y, s1 * outerR).setColor(r, g, b, a);
            vc.addVertex(pose, c0 * outerR, y, s0 * outerR).setColor(r, g, b, a);
            // Bottom face (visible from underneath!)
            vc.addVertex(pose, c0 * outerR, y, s0 * outerR).setColor(r, g, b, a);
            vc.addVertex(pose, c1 * outerR, y, s1 * outerR).setColor(r, g, b, a);
            vc.addVertex(pose, c1 * innerR, y, s1 * innerR).setColor(r, g, b, 0);
            vc.addVertex(pose, c0 * innerR, y, s0 * innerR).setColor(r, g, b, 0);
        }
    }

    private static void drawEnergyDome(PoseStack.Pose pose, VertexConsumer vc, float radius,
                                       int segs, int rings, int r, int g, int b, int alpha, float vScroll) {
        for (int ri = 0; ri < rings; ri++) {
            float p0 = (float) (ri * (Math.PI * 0.55) / rings) - 0.12F;
            float p1 = (float) ((ri + 1) * (Math.PI * 0.55) / rings) - 0.12F;
            float y0 = Mth.sin(p0) * radius;
            float r0 = Mth.cos(p0) * radius;
            float y1 = Mth.sin(p1) * radius;
            float r1 = Mth.cos(p1) * radius;
            int a0 = (int) (alpha * (1.0F - (float) ri / (rings + 1)));
            int a1 = (int) (alpha * (1.0F - (float) (ri + 1) / (rings + 1)));
            // Shift upper dome slightly toward weeping violet for cosmic soulfire depth
            int tr = (int) Mth.lerp((float) ri / rings, r, 155);
            int tg = (int) Mth.lerp((float) ri / rings, g, 90);

            for (int si = 0; si < segs; si++) {
                float th0 = (float) (si * Math.PI * 2.0 / segs);
                float th1 = (float) ((si + 1) * Math.PI * 2.0 / segs);
                float c0 = Mth.cos(th0), s0 = Mth.sin(th0);
                float c1 = Mth.cos(th1), s1 = Mth.sin(th1);

                vc.addVertex(pose, c0 * r0, y0, s0 * r0).setColor(tr, tg, b, a0).setUv(0, vScroll).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
                vc.addVertex(pose, c1 * r0, y0, s1 * r0).setColor(tr, tg, b, a0).setUv(1, vScroll).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
                vc.addVertex(pose, c1 * r1, y1, s1 * r1).setColor(tr, tg, b, a1).setUv(1, vScroll + 0.35F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
                vc.addVertex(pose, c0 * r1, y1, s0 * r1).setColor(tr, tg, b, a1).setUv(0, vScroll + 0.35F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            }
        }
    }

    private static void drawVerticalPillar(PoseStack.Pose pose, VertexConsumer vc, float yBottom, float height,
                                           float radius, int br, int bg, int bb, int tr, int tg, int tb,
                                           int alpha, float vScroll) {
        if (alpha <= 2 || radius <= 0.01F) return;
        int sides = 8;
        float topRad = radius * 0.35F;
        float yTop = yBottom + height;
        for (int i = 0; i < sides; i++) {
            float a0 = (float) (i * Math.PI * 2.0 / sides);
            float a1 = (float) ((i + 1) * Math.PI * 2.0 / sides);
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);

            vc.addVertex(pose, c0 * radius, yBottom, s0 * radius).setColor(br, bg, bb, alpha).setUv(0, vScroll).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, c1 * radius, yBottom, s1 * radius).setColor(br, bg, bb, alpha).setUv(1, vScroll).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, c1 * topRad, yTop, s1 * topRad).setColor(tr, tg, tb, 0).setUv(1, vScroll + 2.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, c0 * topRad, yTop, s0 * topRad).setColor(tr, tg, tb, 0).setUv(0, vScroll + 2.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        }
    }

    private static void drawGlowingOctahedron(PoseStack.Pose pose, VertexConsumer vc, float r,
                                              int cr, int cg, int cb, int a) {
        if (a <= 2) return;
        float[][] ring = {{r, 0, 0}, {0, 0, r}, {-r, 0, 0}, {0, 0, -r}};
        for (int i = 0; i < 4; i++) {
            float[] p0 = ring[i];
            float[] p1 = ring[(i + 1) % 4];
            // Upper pyramid quad (degenerate tip) both windings
            vc.addVertex(pose, p0[0], 0, p0[2]).setColor(cr, cg, cb, a);
            vc.addVertex(pose, p1[0], 0, p1[2]).setColor(cr, cg, cb, a);
            vc.addVertex(pose, 0, r, 0).setColor(255, 255, 255, a);
            vc.addVertex(pose, 0, r, 0).setColor(255, 255, 255, a);

            vc.addVertex(pose, 0, r, 0).setColor(255, 255, 255, a);
            vc.addVertex(pose, 0, r, 0).setColor(255, 255, 255, a);
            vc.addVertex(pose, p1[0], 0, p1[2]).setColor(cr, cg, cb, a);
            vc.addVertex(pose, p0[0], 0, p0[2]).setColor(cr, cg, cb, a);

            // Lower pyramid
            vc.addVertex(pose, p1[0], 0, p1[2]).setColor(cr, cg, cb, a);
            vc.addVertex(pose, p0[0], 0, p0[2]).setColor(cr, cg, cb, a);
            vc.addVertex(pose, 0, -r, 0).setColor(155, 90, 255, a / 2);
            vc.addVertex(pose, 0, -r, 0).setColor(155, 90, 255, a / 2);
        }
    }

    private static void drawSoulLightningArc(PoseStack.Pose pose, VertexConsumer vc, Vec3 end, float width,
                                             long seed, int r0, int g0, int b0, int r1, int g1, int b1, int alpha) {
        if (alpha <= 2) return;
        int steps = 6;
        Vec3[] pts = new Vec3[steps + 1];
        pts[0] = Vec3.ZERO;
        pts[steps] = end;

        Vec3 dir = end.lengthSqr() > 1e-4 ? end.normalize() : new Vec3(1, 0, 0);
        Vec3 side = Math.abs(dir.y) < 0.9 ? dir.cross(new Vec3(0, 1, 0)).normalize() : new Vec3(1, 0, 0);
        Vec3 up = side.cross(dir).normalize();

        for (int i = 1; i < steps; i++) {
            float t = (float) i / steps;
            float arch = Mth.sin(t * Mth.PI);
            float j1 = (hashFloat(seed + i * 17L) - 0.5F) * 0.65F * arch;
            float j2 = (hashFloat(seed + i * 53L) - 0.35F) * 0.65F * arch;
            pts[i] = end.scale(t).add(side.scale(j1)).add(up.scale(j2 + 0.35F * arch));
        }

        for (int i = 0; i < steps; i++) {
            float t0 = (float) i / steps;
            float t1 = (float) (i + 1) / steps;
            int cr0 = (int) Mth.lerp(t0, r0, r1);
            int cg0 = (int) Mth.lerp(t0, g0, g1);
            int cb0 = (int) Mth.lerp(t0, b0, b1);
            int cr1 = (int) Mth.lerp(t1, r0, r1);
            int cg1 = (int) Mth.lerp(t1, g0, g1);
            int cb1 = (int) Mth.lerp(t1, b0, b1);

            Vec3 a = pts[i];
            Vec3 bPt = pts[i + 1];
            // Crossed ribbon pair (horizontal + vertical thickness) both windings so visible from ALL angles!
            addDoubleSidedQuad(pose, vc, a, bPt, side.scale(width), cr0, cg0, cb0, cr1, cg1, cb1, alpha);
            addDoubleSidedQuad(pose, vc, a, bPt, up.scale(width), cr0, cg0, cb0, cr1, cg1, cb1, alpha);
        }
    }

    private static void drawHomingSoulComet(PoseStack.Pose pose, VertexConsumer vc, Vec3 relEnd,
                                            float progress, float curveSign) {
        // Comet head zips smoothly from 0 -> 1 in first 55% of lifetime, tail gracefully catches up & fades!
        float headT = Mth.clamp(progress / 0.55F, 0.0F, 1.0F);
        float tailT = Mth.clamp((progress - 0.20F) / 0.72F, 0.0F, 1.0F);
        if (tailT >= 0.99F) return;

        double dist = relEnd.length();
        Vec3 side = relEnd.horizontalDistanceSqr() > 1e-4
                ? new Vec3(-relEnd.z, 0, relEnd.x).normalize()
                : new Vec3(1, 0, 0);
        Vec3 up = new Vec3(0, 1, 0);
        double lateral = Math.min(2.2, dist * 0.14) * curveSign;
        double archH = Math.min(3.0, 0.8 + dist * 0.12);

        int steps = 10;
        float fade = 1.0F - Mth.clamp((progress - 0.55F) / 0.45F, 0.0F, 1.0F);
        for (int i = 0; i < steps; i++) {
            float u0 = Mth.lerp((float) i / steps, tailT, headT);
            float u1 = Mth.lerp((float) (i + 1) / steps, tailT, headT);
            Vec3 p0 = evalCometPoint(relEnd, side, lateral, archH, u0);
            Vec3 p1 = evalCometPoint(relEnd, side, lateral, archH, u1);
            float segFrac0 = (float) i / steps;
            float segFrac1 = (float) (i + 1) / steps;
            float w = Mth.lerp(segFrac1, 0.03F, 0.12F) * fade;
            int a = (int) (220.0F * segFrac1 * fade);
            int r0 = (int) Mth.lerp(segFrac0, 155, 196);
            int g0 = (int) Mth.lerp(segFrac0, 66, 255);
            int r1 = (int) Mth.lerp(segFrac1, 155, 225);
            int g1 = (int) Mth.lerp(segFrac1, 66, 255);
            addDoubleSidedQuad(pose, vc, p0, p1, side.scale(w), r0, g0, 255, r1, g1, 255, a);
            addDoubleSidedQuad(pose, vc, p0, p1, up.scale(w), r0, g0, 255, r1, g1, 255, a);
        }

        // Bright comet head spark while in flight
        if (headT < 0.99F) {
            Vec3 head = evalCometPoint(relEnd, side, lateral, archH, headT);
            float hr = 0.20F;
            addDoubleSidedQuad(pose, vc, head.add(-hr, 0, 0), head.add(hr, 0, 0), up.scale(hr), 210, 255, 255, 210, 255, 255, 240);
            addDoubleSidedQuad(pose, vc, head.add(0, 0, -hr), head.add(0, 0, hr), up.scale(hr), 210, 255, 255, 210, 255, 255, 240);
        }
    }

    private static Vec3 evalCometPoint(Vec3 end, Vec3 side, double lateral, double archH, float u) {
        double bell = Math.sin(u * Math.PI);
        return end.scale(u).add(side.scale(lateral * bell)).add(0, archH * bell, 0);
    }

    private static void addDoubleSidedQuad(PoseStack.Pose pose, VertexConsumer vc, Vec3 a, Vec3 b, Vec3 off,
                                           int r0, int g0, int b0, int r1, int g1, int b1, int alpha) {
        float ax1 = (float) (a.x - off.x), ay1 = (float) (a.y - off.y), az1 = (float) (a.z - off.z);
        float ax2 = (float) (a.x + off.x), ay2 = (float) (a.y + off.y), az2 = (float) (a.z + off.z);
        float bx1 = (float) (b.x - off.x), by1 = (float) (b.y - off.y), bz1 = (float) (b.z - off.z);
        float bx2 = (float) (b.x + off.x), by2 = (float) (b.y + off.y), bz2 = (float) (b.z + off.z);

        vc.addVertex(pose, ax1, ay1, az1).setColor(r0, g0, b0, alpha);
        vc.addVertex(pose, ax2, ay2, az2).setColor(r0, g0, b0, alpha);
        vc.addVertex(pose, bx2, by2, bz2).setColor(r1, g1, b1, alpha);
        vc.addVertex(pose, bx1, by1, bz1).setColor(r1, g1, b1, alpha);

        vc.addVertex(pose, bx1, by1, bz1).setColor(r1, g1, b1, alpha);
        vc.addVertex(pose, bx2, by2, bz2).setColor(r1, g1, b1, alpha);
        vc.addVertex(pose, ax2, ay2, az2).setColor(r0, g0, b0, alpha);
        vc.addVertex(pose, ax1, ay1, az1).setColor(r0, g0, b0, alpha);
    }

    private static float hashFloat(long x) {
        x = (x ^ (x >>> 30)) * 0xbf58476d1ce4e5b9L;
        x = (x ^ (x >>> 27)) * 0x94d049bb133111ebL;
        x = x ^ (x >>> 31);
        return ((x >>> 40) & 0xFFFFFF) / (float) 0x1000000;
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ACTIVE_BURSTS.clear();
        cameraShakeTrauma = 0.0F;
    }

    private SoulBurstVfxManager() {}
}
