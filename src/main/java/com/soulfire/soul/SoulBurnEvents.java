package com.soulfire.soul;

import com.soulfire.SoulfireMod;
import com.soulfire.block.SoulBrazierBlock;
import com.soulfire.entity.CinderedSkeletonEntity;
import com.soulfire.entity.DarkSoulCoreEntity;
import com.soulfire.entity.SoulBlazeEntity;
import com.soulfire.entity.SoulEmberEntity;
import com.soulfire.entity.SoulLanternEntity;
import com.soulfire.entity.SoulSovereignEntity;
import com.soulfire.entity.SovereignLanternEntity;
import com.soulfire.item.SoulStaffItem;
import com.soulfire.network.SoulBurstVfxPayload;
import com.soulfire.registry.ModAttachments;
import com.soulfire.registry.ModBlocks;
import com.soulfire.registry.ModDamageTypes;
import com.soulfire.registry.ModEnchantments;
import com.soulfire.registry.ModItems;
import com.soulfire.registry.ModMobEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Runtime event driver for SM-1:
 * - Strict separation between Soul Burn (MobEffect) and Soul Fire ignition (blue flames)
 * - Fire-immune mobs remain immune to Soul Fire unless afflicted with Soul Burn
 * - Soul-Flint-lit Soul Fire on Soul Sand/Soil inflicts Soul Burn
 * - Soul-Ignited TNT non-destructive detonation applying Soul Burn in blast radius
 * - Enchantments (Soul Aspect / Soul Flame), terrain synergies, death harvest, and client sync
 */
@EventBusSubscriber(modid = SoulfireMod.MOD_ID)
public final class SoulBurnEvents {

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        Entity entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel serverLevel)) return;

        // Visual sparks on primed Soul TNT while fuse counts down
        if (entity instanceof PrimedTnt tnt && SoulBurnHelper.isSoulTnt(tnt)) {
            if (tnt.tickCount % 2 == 0) {
                serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                        tnt.getX(), tnt.getY() + 0.65, tnt.getZ(),
                        2, 0.22, 0.25, 0.22, 0.02);
            }
            if (tnt.tickCount % 6 == 0) {
                serverLevel.sendParticles(ParticleTypes.SOUL,
                        tnt.getX(), tnt.getY() + 0.85, tnt.getZ(),
                        1, 0.18, 0.15, 0.18, 0.02);
            }
            return;
        }

        if (!(entity instanceof LivingEntity living)) return;

        // Soul Ward immediately cleanses both Soul Burn and Soul Fire; standing in Soul-Flint-lit Soul Fire
        // triggers a debounced Ward block check instead of leaving flames burning.
        if (living.hasEffect(ModMobEffects.SOUL_WARD)) {
            SoulBurnHelper.clearAllSoulStates(living);
            if (living.tickCount % 4 == 0 && serverLevel.getBlockState(living.blockPosition()).is(Blocks.SOUL_FIRE)) {
                living.clearFire();
                if (SoulLitFireSavedData.get(serverLevel).isSoulLit(serverLevel, living.blockPosition())) {
                    SoulBurnHelper.ensureSoulBurnEffect(living, 100, 1);
                }
            }
            return;
        }

        // Standing directly inside minecraft:soul_fire
        if (living.tickCount % 4 == 0 && serverLevel.getBlockState(living.blockPosition()).is(Blocks.SOUL_FIRE)) {
            BlockPos firePos = living.blockPosition();
            if (SoulLitFireSavedData.get(serverLevel).isSoulLit(serverLevel, firePos)) {
                // Soul Flint & Steel fire on Soul Sand / Soul Soil ensures at least Soul Burn I (without infinite passive stacking)
                SoulBurnHelper.ensureSoulBurnEffect(living, 100, 1);
            }
            // Apply blue Soul Fire flames (blocked automatically for fire-immune mobs without Soul Burn)
            SoulBurnHelper.applySoulFire(living, 80, false);
        }

        boolean hasSoulBurn = living.hasEffect(ModMobEffects.SOUL_BURN);

        // Fire-immune mobs afflicted with Soul Burn also take damage from lit Soul Campfires!
        if (hasSoulBurn && living.tickCount % 20 == 0 && SoulBurnHelper.isFireImmuneEntity(living)) {
            BlockState here = serverLevel.getBlockState(living.blockPosition());
            BlockState below = serverLevel.getBlockState(living.blockPosition().below());
            boolean onLitSoulCampfire = (here.is(Blocks.SOUL_CAMPFIRE) && here.getValue(CampfireBlock.LIT))
                    || (below.is(Blocks.SOUL_CAMPFIRE) && below.getValue(CampfireBlock.LIT));
            if (onLitSoulCampfire) {
                living.hurt(ModDamageTypes.soulBurn(serverLevel), 2.0F);
                SoulBurnHelper.applySoulFire(living, 40, false);
            }
        }

        if (!living.hasData(ModAttachments.SOUL_BURN.get())) {
            if (!hasSoulBurn) return;
            // Ensure entities given Soul Burn externally (e.g. /effect command) sync cleanly to all clients
            SoulBurnData newlyAttached = living.getData(ModAttachments.SOUL_BURN.get());
            SoulBurnHelper.syncToTracking(living, newlyAttached, true);
        }

        SoulBurnData data = living.getData(ModAttachments.SOUL_BURN.get());

        if (data.getBurstCooldown() > 0) {
            data.setBurstCooldown(data.getBurstCooldown() - 1);
        }

        int fireTicks = data.getSoulFireTicks();
        if (fireTicks > 0) {
            boolean fireImmune = SoulBurnHelper.isFireImmuneEntity(living);
            if (fireImmune && !hasSoulBurn) {
                // Fire-immune entity lost Soul Burn -> immediately extinguish Soul Fire
                data.setSoulFireTicks(0);
                data.setReinforced(false);
            } else {
                // Keep vanilla orange fire suppressed while burning in blue Soul Fire
                if (living.getRemainingFireTicks() > 0) {
                    living.clearFire();
                }

                // Cold flame decay: rain does NOT extinguish; water decays faster
                int decay = living.isInWater() ? 3 : 1;
                int remaining = Math.max(0, fireTicks - decay);
                data.setSoulFireTicks(remaining);

                // Continuous Soul Fire DoT every 20 ticks
                if (remaining > 0 && remaining % 20 == 0) {
                    boolean reinforced = SoulBurnHelper.isReinforced(living, data);
                    float dmg = fireImmune
                            ? (reinforced ? 2.5F : 2.0F)
                            : (reinforced ? 1.5F : 1.0F);
                    living.hurt(ModDamageTypes.soulBurn(serverLevel), dmg);

                    serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                            living.getX(), living.getY() + living.getBbHeight() * 0.55, living.getZ(),
                            4, living.getBbWidth() * 0.35, living.getBbHeight() * 0.25, living.getBbWidth() * 0.35, 0.02);
                }

                if (remaining == 0) {
                    data.setReinforced(false);
                }
            }
        }

        // Soul Burn terrain synergies every 10 ticks
        if (hasSoulBurn && living.tickCount % 10 == 0) {
            if (SoulBurnHelper.isStandingOnSoulSand(living)) {
                living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 35, 1, true, false, true));
            } else if (SoulBurnHelper.isStandingOnSoulSoil(living)) {
                serverLevel.sendParticles(ParticleTypes.SOUL, living.getX(), living.getY() + 0.15, living.getZ(),
                        1, 0.25, 0.05, 0.25, 0.01);
            }
        }

        // Sync any transition (Soul Burn expiry/milk cure, Soul Fire expiry, Reinforced change)
        SoulBurnHelper.syncToTracking(living, data, false);
    }

    @SubscribeEvent
    public static void onEnderTeleport(EntityTeleportEvent.EnderEntity event) {
        Entity entity = event.getEntity();
        if (SoulBurnHelper.hasSoulBurn(entity) && SoulBurnHelper.isStandingOnSoulSand(entity)) {
            event.setCanceled(true);
            if (entity.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                        entity.getX(), entity.getY() + 1.0, entity.getZ(),
                        10, 0.35, 0.6, 0.35, 0.03);
            }
        }
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide) return;
        // Mark arrows fired from a Bow or Crossbow (including Multishot & Piercing) enchanted with soulfire:soul_flame (levels 1..2)!
        if (event.getEntity() instanceof AbstractArrow arrow && !(arrow instanceof ThrownTrident)) {
            ItemStack weapon = arrow.getWeaponItem();
            int flameLevel = (weapon != null && !weapon.isEmpty())
                    ? ModEnchantments.getLevel(event.getLevel(), weapon, ModEnchantments.SOUL_FLAME)
                    : 0;
            if (flameLevel <= 0 && arrow.getOwner() instanceof LivingEntity shooter) {
                ItemStack fallback = shooter.getUseItem();
                if (!fallback.isEmpty()) {
                    flameLevel = ModEnchantments.getLevel(event.getLevel(), fallback, ModEnchantments.SOUL_FLAME);
                }
                if (flameLevel <= 0) {
                    flameLevel = Math.max(
                            ModEnchantments.getLevel(event.getLevel(), shooter.getMainHandItem(), ModEnchantments.SOUL_FLAME),
                            ModEnchantments.getLevel(event.getLevel(), shooter.getOffhandItem(), ModEnchantments.SOUL_FLAME)
                    );
                }
            }
            if (flameLevel > 0) {
                SoulBurnHelper.markSoulArrow(arrow, flameLevel);
            }
        }
    }

    @SubscribeEvent
    public static void onProjectileImpact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof AbstractArrow arrow)) return;
        if (!(arrow.level() instanceof ServerLevel sl)) return;
        if (!SoulBurnHelper.isSoulArrow(arrow)) return;

        if (event.getRayTraceResult() instanceof BlockHitResult bhr) {
            BlockPos hitPos = bhr.getBlockPos();
            BlockState hitState = sl.getBlockState(hitPos);
            if (hitState.is(Blocks.TNT)) {
                LivingEntity igniter = arrow.getOwner() instanceof LivingEntity l ? l : null;
                SoulBurnHelper.igniteSoulTnt(sl, hitPos, igniter);
                arrow.discard();
                event.setCanceled(true);
            } else if (hitState.is(BlockTags.CAMPFIRES) && CampfireBlock.canLight(hitState)) {
                // Match vanilla Flame arrow block-lighting behavior
                sl.setBlock(hitPos, hitState.setValue(CampfireBlock.LIT, true), 11);
            } else if (hitState.is(ModBlocks.SOUL_BRAZIER.get()) && !hitState.getValue(SoulBrazierBlock.LIT)) {
                sl.setBlock(hitPos, hitState.setValue(SoulBrazierBlock.LIT, true), 11);
            } else if (CandleBlock.canLight(hitState) || CandleCakeBlock.canLight(hitState)) {
                sl.setBlock(hitPos, hitState.setValue(AbstractCandleBlock.LIT, true), 11);
            }
        }
    }

    @SubscribeEvent
    public static void onExplosionDetonate(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        Explosion explosion = event.getExplosion();
        Entity direct = explosion.getDirectSourceEntity();
        if (!(direct instanceof PrimedTnt tnt && SoulBurnHelper.isSoulTnt(tnt))) return;

        // Soul-ignited TNT NEVER destroys blocks and never destroys drops/lanterns with vanilla blast damage!
        event.getAffectedBlocks().clear();
        event.getAffectedEntities().clear();

        Vec3 center = explosion.center();
        double radius = Math.max(6.0, explosion.radius() * 2.0); // Standard TNT radius 4.0 -> 8.0m AoE!
        double radiusSqr = radius * radius;
        LivingEntity igniter = tnt.getOwner();

        AABB box = new AABB(center, center).inflate(radius);
        List<LivingEntity> victims = sl.getEntitiesOfClass(LivingEntity.class, box, candidate -> {
            if (candidate instanceof SoulLanternEntity) return false;
            if (!candidate.isAlive() || candidate.isSpectator()) return false;
            if (igniter != null && (candidate == igniter || candidate.isAlliedTo(igniter))) return false;
            if (candidate instanceof TamableAnimal pet && igniter != null && igniter.getUUID().equals(pet.getOwnerUUID())) {
                return false;
            }
            return candidate.distanceToSqr(center) <= radiusSqr;
        });

        // Snapshot partition BEFORE mutating any state:
        // - Already Soul Burning -> trigger Soul Burst (highest stack first!)
        // - Not yet Soul Burning -> apply Soul Burn AFTER bursts so freshly-burned mobs are NEVER detonated by this TNT!
        List<LivingEntity> alreadyBurning = new ArrayList<>();
        List<LivingEntity> unburned = new ArrayList<>();
        List<Vec3> arcTargets = new ArrayList<>();

        for (LivingEntity victim : victims) {
            if (SoulBurnHelper.hasSoulBurn(victim)) {
                alreadyBurning.add(victim);
            } else {
                unburned.add(victim);
            }
            if (arcTargets.size() < 16) {
                arcTargets.add(new Vec3(victim.getX(), victim.getY() + victim.getBbHeight() * 0.5, victim.getZ()));
            }
        }

        if (alreadyBurning.size() > 1) {
            alreadyBurning.sort(Comparator
                    .comparingInt((LivingEntity e) -> SoulBurnHelper.getSoulBurnLevel(e)).reversed()
                    .thenComparingDouble(e -> e.distanceToSqr(center)));
        }

        // Special Boss Counterplay 1: Soul TNT detonating near a charging Giant Purple Lantern counter-blasts it!
        List<SovereignLanternEntity> enemyLanterns = sl.getEntitiesOfClass(SovereignLanternEntity.class, box,
                l -> l.isAlive() && l.distanceToSqr(center) <= radiusSqr);
        for (SovereignLanternEntity enemyLantern : enemyLanterns) {
            enemyLantern.triggerSoulTntCounterBlast(sl, igniter);
        }

        // Phase 1: Detonate Soul Burst on entities that ALREADY had Soul Burn prior to this TNT explosion
        boolean shatteredBoss = false;
        for (LivingEntity burning : alreadyBurning) {
            if (burning.isAlive() && SoulBurnHelper.hasSoulBurn(burning)) {
                boolean bursted = SoulBurnHelper.triggerSoulBurst(burning, tnt, igniter);
                if (bursted && burning instanceof SoulSovereignEntity boss) {
                    // Special Boss Counterplay 2: Soul TNT on an already-Soul-Burning Boss ALWAYS shatters carapace immediately!
                    boss.onSoulBurstHit(SoulSovereignEntity.BRITTLENESS_THRESHOLD, true);
                    shatteredBoss = true;
                }
            }
        }

        // Sync-detonate nearby fragile Dark Soul Cores when Soul TNT shatters the Boss or blasts right beside them
        final boolean bossShattered = shatteredBoss;
        for (DarkSoulCoreEntity core : sl.getEntitiesOfClass(DarkSoulCoreEntity.class, box,
                c -> c.isAlive() && (bossShattered || c.distanceToSqr(center) <= radiusSqr))) {
            core.hurt(ModDamageTypes.soulBurst(sl, tnt, igniter), 24.0F);
        }

        // Phase 2: Inflict Soul Burn on entities that did NOT have Soul Burn (guaranteed never detonated by Phase 1!)
        int freshStacks = 1 + SoulStaffItem.getHeldSoulKindleLevel(igniter);
        for (LivingEntity fresh : unburned) {
            if (fresh.isAlive()) {
                SoulBurnHelper.addSoulBurnStacks(fresh, 160, freshStacks);
            }
        }

        sl.playSound(null, center.x, center.y, center.z, SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.BLOCKS, 1.35F, 0.78F);
        sl.playSound(null, center.x, center.y, center.z, SoundEvents.SOUL_ESCAPE.value(), SoundSource.BLOCKS, 1.5F, 0.92F);
        sl.playSound(null, center.x, center.y, center.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.15F, 1.35F);

        PacketDistributor.sendToPlayersNear(sl, null, center.x, center.y, center.z, 64.0,
                new SoulBurstVfxPayload(center.x, center.y + 0.35, center.z, (float) radius,
                        SoulBurstVfxPayload.STYLE_SUPER_BURST, arcTargets));
    }

    private static final ResourceLocation SOUL_ASPECT_DAMAGE_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "soul_aspect_attack_damage");

    /**
     * Deducts {@code 2.5 * a} directly from the weapon's {@link Attributes#ATTACK_DAMAGE} attribute
     * so BOTH the inventory Attack Damage tooltip and actual melee combat damage reflect the exact reduction!
     */
    @SubscribeEvent
    public static void onItemAttributeModifiers(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) return;

        ItemEnchantments enchants = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        if (enchants.isEmpty()) return;

        int soulAspectLevel = 0;
        for (var entry : enchants.entrySet()) {
            if (entry.getKey().is(ModEnchantments.SOUL_ASPECT)) {
                soulAspectLevel = entry.getIntValue();
                break;
            }
        }
        if (soulAspectLevel <= 0) return;

        double penalty = 2.5 * soulAspectLevel;
        ItemAttributeModifiers.Entry baseEntry = null;
        for (ItemAttributeModifiers.Entry entry : event.getModifiers()) {
            if (entry.attribute().equals(Attributes.ATTACK_DAMAGE)
                    && entry.modifier().id().equals(Item.BASE_ATTACK_DAMAGE_ID)
                    && entry.modifier().operation() == AttributeModifier.Operation.ADD_VALUE) {
                baseEntry = entry;
                break;
            }
        }

        if (baseEntry != null) {
            // Player base ATTACK_DAMAGE is 1.0, so clamping item base modifier to >= -1.0 displays a clean "0" minimum.
            double newAmount = Math.max(-1.0, baseEntry.modifier().amount() - penalty);
            event.replaceModifier(
                    Attributes.ATTACK_DAMAGE,
                    new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, newAmount, AttributeModifier.Operation.ADD_VALUE),
                    baseEntry.slot()
            );
        } else {
            event.addModifier(
                    Attributes.ATTACK_DAMAGE,
                    new AttributeModifier(SOUL_ASPECT_DAMAGE_MODIFIER_ID, -penalty, AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.MAINHAND
            );
        }
    }

    /**
     * Left-clicking a block while holding {@link SoulStaffItem} in the main hand paired with a ready offhand
     * Soul Lantern shoots a Soul Fireball instead of breaking the block (works in both Survival and Creative).
     */
    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        Player player = event.getEntity();
        ItemStack mainHand = player.getMainHandItem();
        if (!mainHand.is(ModItems.SOUL_STAFF.get()) || player.isSpectator()) return;
        if (!SoulStaffItem.hasReadyOffhandLantern(player)) return;

        event.setCanceled(true);
        if (event.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START
                && player.level() instanceof ServerLevel sl) {
            SoulStaffItem.tryFireballLeftClick(sl, player, mainHand);
        }
    }

    /**
     * - Left-clicking an entity with {@link SoulStaffItem} + ready offhand Soul Lantern fires a Soul Fireball
     *   (preserving punching deployed {@link SoulLanternEntity} to recall and deflecting incoming {@link Projectile}s).
     * - When a weak weapon (e.g. Wooden/Golden/Stone sword with Soul Aspect II) has its total Attack Damage reduced to 0,
     *   vanilla {@code Player.attack} skips calling {@code target.hurt(...)}. Ensure Soul Burn + Soul Fire still apply!
     */
    @SubscribeEvent
    public static void onPlayerAttackEntity(AttackEntityEvent event) {
        Player player = event.getEntity();
        ItemStack mainHand = player.getMainHandItem();

        if (mainHand.is(ModItems.SOUL_STAFF.get()) && !player.isSpectator()
                && SoulStaffItem.hasReadyOffhandLantern(player)) {
            Entity target = event.getTarget();
            // Always allow recalling deployed lanterns and deflecting incoming fireballs!
            if (target instanceof SoulLanternEntity || target instanceof Projectile) {
                return;
            }
            event.setCanceled(true);
            if (player.level() instanceof ServerLevel sl) {
                SoulStaffItem.tryFireballLeftClick(sl, player, mainHand);
            }
            return;
        }

        if (!(player.level() instanceof ServerLevel sl)) return;
        if (!(event.getTarget() instanceof LivingEntity livingTarget)
                || livingTarget instanceof SoulLanternEntity
                || !livingTarget.isAttackable()) return;

        int level = ModEnchantments.getLevel(sl, mainHand, ModEnchantments.SOUL_ASPECT);
        if (level <= 0) return;

        double attrDmg = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        if (attrDmg > 0.0) return;

        DamageSource src = player.damageSources().playerAttack(player);
        float enchantedDmg = EnchantmentHelper.modifyDamage(sl, mainHand, livingTarget, src, 0.0F);
        if (enchantedDmg > 0.0F) return; // Sharpness/Smite/Bane > 0, vanilla Player.attack will call hurt() normally

        if (livingTarget.invulnerableTime <= 10) {
            // Triggers onLivingIncomingDamage exactly once to apply Soul Burn + Soul Fire (0 damage, no double-stack!)
            livingTarget.hurt(src, 0.0F);
        }
    }

    /**
     * Soul Lure (诱魂 I): when a hostile mob tries to acquire or switch targets while within range of an
     * active Soul Lure lantern, redirect its targeting to prioritize the nearest lure lantern.
     */
    @SubscribeEvent
    public static void onLivingChangeTarget(LivingChangeTargetEvent event) {
        if (!(event.getEntity() instanceof Mob mob)) return;
        if (!(mob.level() instanceof ServerLevel sl)) return;
        if (!SoulLanternEntity.isLureEligible(mob)) return;

        LivingEntity proposed = event.getNewAboutToBeSetTarget();
        if (proposed instanceof SoulLanternEntity lantern && lantern.hasSoulLure() && lantern.isAlive() && !lantern.isFinished()) {
            return;
        }

        SoulLanternEntity nearestLure = SoulLanternEntity.findNearestLureLantern(sl, mob);
        if (nearestLure != null && proposed != nearestLure) {
            event.setNewAboutToBeSetTarget(nearestLure);
        }
    }

    @SubscribeEvent
    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide || target instanceof SoulLanternEntity) return;

        DamageSource source = event.getSource();
        Entity direct = source.getDirectEntity();
        Entity attacker = source.getEntity();

        // 0. Soul Ward (镇魂, level p = amplifier + 1) pre-armor rules:
        //    - Rule 1: Full immunity to all Soul Fire / Soul Campfire damage regardless of level p.
        //    - Rule 3: Soul Burst damage multiplied by 1 / (p + 1) BEFORE armor / Protection / Resistance!
        MobEffectInstance ward = target.getEffect(ModMobEffects.SOUL_WARD);
        if (ward != null) {
            if (source.is(DamageTypes.IN_FIRE) || source.is(DamageTypes.CAMPFIRE)) {
                BlockState here = target.level().getBlockState(target.blockPosition());
                BlockState below = target.level().getBlockState(target.blockPosition().below());
                if (here.is(Blocks.SOUL_FIRE) || here.is(Blocks.SOUL_CAMPFIRE)
                        || below.is(Blocks.SOUL_FIRE) || below.is(Blocks.SOUL_CAMPFIRE)) {
                    target.clearFire();
                    event.setCanceled(true);
                    return;
                }
            }
            if (source.is(ModDamageTypes.SOUL_BURN) && direct == null && attacker == null) {
                event.setCanceled(true);
                return;
            }
            if (source.is(ModDamageTypes.SOUL_BURST)) {
                int p = ward.getAmplifier() + 1;
                event.setAmount(event.getAmount() / (float) (p + 1));
            }
        }

        boolean outsideIFrames = target.invulnerableTime <= 10;

        // 1. Thrown Trident with Soul Aspect (level a = 1..2):
        //    - Thrown damage -2.5a (same penalty as melee Soul Aspect)
        //    - Same Soul Aspect rule: unburned -> (8 + a)s; existing Soul Burn -> stack +a without refreshing duration
        //      (refreshes to 2s floor if remaining < 2s), plus 4a seconds of Soul Fire
        if (direct instanceof ThrownTrident trident) {
            ItemStack tridentStack = trident.getWeaponItem();
            int aspectLevel = (tridentStack != null && !tridentStack.isEmpty())
                    ? ModEnchantments.getLevel(target.level(), tridentStack, ModEnchantments.SOUL_ASPECT)
                    : 0;
            if (aspectLevel > 0) {
                event.setAmount(Math.max(0.0F, event.getAmount() - 2.5F * aspectLevel));
                if (outsideIFrames) {
                    int burnTicks = (8 + aspectLevel) * 20;
                    int fireTicks = 80 * aspectLevel;
                    SoulBurnHelper.applySoulAspectBurnAndFire(target, burnTicks, fireTicks, aspectLevel, aspectLevel >= 2);
                }
            }
        } else if (direct instanceof AbstractArrow arrow && SoulBurnHelper.isSoulArrow(arrow)) {
            // 2. Soul Arrow hit (Bow, Crossbow incl. Multishot & Piercing, or world Soul Fire / Cindered Skeleton):
            //    - Enchanted Soul Flame (level a = 1..2): ranged damage -3a, Soul Burn (6 + 2a)s (+a stacks), Soul Fire 5s (100t)
            //    - Arrow shot through world Soul Fire / Cindered Skeleton (level 0): no penalty, Soul Burn 6s (+1 stack), Soul Fire 5s (100t)
            int flameLevel = SoulBurnHelper.getSoulFlameLevel(arrow);
            if (flameLevel > 0) {
                event.setAmount(Math.max(0.0F, event.getAmount() - 3.0F * flameLevel));
                if (outsideIFrames) {
                    int burnTicks = (6 + 2 * flameLevel) * 20;
                    SoulBurnHelper.applySoulBurnAndFire(target, burnTicks, 100, flameLevel, flameLevel >= 2);
                }
            } else if (outsideIFrames) {
                SoulBurnHelper.applySoulBurnAndFire(target, 120, 100, 1, false);
            }
        }

        // 3. Melee Soul Aspect enchantment (Sword / Mace / Trident, level a = 1..2):
        //    - Melee damage reduction (-2.5a) is applied directly to the weapon's ATTACK_DAMAGE attribute in onItemAttributeModifiers!
        //    - Unburned target -> Soul Burn (8 + a)s (+a stacks); already Soul Burning -> stack +a without refreshing duration
        //      (refreshes to 2s floor if remaining < 2s), plus Soul Fire 4a seconds (80a ticks, matching vanilla Fire Aspect)
        if (direct instanceof LivingEntity melee && direct == attacker && isMeleeAttack(source)) {
            int level = ModEnchantments.getLevel(target.level(), melee.getMainHandItem(), ModEnchantments.SOUL_ASPECT);
            if (level <= 0 && melee.isAutoSpinAttack()) {
                level = ModEnchantments.getLevel(target.level(), melee.getOffhandItem(), ModEnchantments.SOUL_ASPECT);
            }
            if (level > 0 && outsideIFrames) {
                int burnTicks = (8 + level) * 20;
                int fireTicks = 80 * level; // Vanilla Fire Aspect: 4s * level
                SoulBurnHelper.applySoulAspectBurnAndFire(target, burnTicks, fireTicks, level, level >= 2);
            }
        }
    }

    private static boolean isMeleeAttack(DamageSource source) {
        return source.is(DamageTypes.PLAYER_ATTACK)
                || source.is(DamageTypes.MOB_ATTACK)
                || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO);
    }

    @SubscribeEvent
    public static void onMobEffectApplicable(MobEffectEvent.Applicable event) {
        if (event.getEffectInstance().is(ModMobEffects.SOUL_BURN)
                && event.getEntity().hasEffect(ModMobEffects.SOUL_WARD)) {
            if (!event.getEntity().level().isClientSide) {
                SoulBurnHelper.tryBlockSoulBurnWithWard(event.getEntity(), false);
            }
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    @SubscribeEvent
    public static void onMobEffectAdded(MobEffectEvent.Added event) {
        LivingEntity living = event.getEntity();
        if (living.level().isClientSide) return;

        MobEffectInstance added = event.getEffectInstance();
        if (added.is(ModMobEffects.SOUL_WARD)) {
            SoulBurnHelper.clearAllSoulStates(living);
            return;
        }
        if (added.is(ModMobEffects.SOUL_BURN)) {
            if (living instanceof SoulBlazeEntity blaze) {
                blaze.onSoulIgnited();
            }
            if (living instanceof CinderedSkeletonEntity cindered && cindered.isAshPile()) {
                Entity source = event.getEffectSource();
                Entity purifier = source instanceof TraceableEntity traceable && traceable.getOwner() != null
                        ? traceable.getOwner()
                        : source;
                cindered.purifyFromAsh(purifier);
            }
            // Note: MobEffectEvent.Added fires right before activeEffects is updated;
            // onEntityTick immediately syncs the authoritative post-merge Soul Burn level to tracking clients.
        }
    }

    @SubscribeEvent
    public static void onLivingDamagePre(LivingDamageEvent.Pre event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide) return;
        MobEffectInstance ward = target.getEffect(ModMobEffects.SOUL_WARD);
        if (ward == null) return;

        // Soul Ward post-armor handling:
        // - Soul Fire immunity & Soul Burst 1/(p+1) pre-armor scaling already ran in onLivingIncomingDamage!
        // - Keep Wither damage reduction (I: -50%, II+: -75%) and mild mitigation on direct non-burst Soul Burn attacks.
        boolean upgraded = ward.getAmplifier() >= 1;
        float witherMult = upgraded ? 0.25F : 0.5F;
        float directSoulMult = upgraded ? 0.35F : 0.55F;

        DamageSource source = event.getSource();
        if (source.is(DamageTypes.WITHER) || source.is(DamageTypes.WITHER_SKULL)) {
            event.setNewDamage(event.getNewDamage() * witherMult);
            return;
        }
        if (source.is(ModDamageTypes.SOUL_BURN)) {
            event.setNewDamage(event.getNewDamage() * directSoulMult);
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity dying = event.getEntity();
        if (!(dying.level() instanceof ServerLevel level)) return;
        if (!(dying instanceof Mob)) return;

        boolean soulAfflicted = SoulBurnHelper.hasSoulBurn(dying)
                || SoulBurnHelper.isOnSoulFire(dying)
                || ModDamageTypes.isSoulDamage(event.getSource());

        // Boss-summoned minions drop ZERO items, but ALWAYS replenish Soul Embers (extra on Soul Burn / Purification!)
        int count;
        if (dying instanceof CinderedSkeletonEntity sk && sk.isBossMinion()) {
            count = sk.wasPurifiedDeath() ? 4 : (soulAfflicted ? 3 : 2);
        } else if (dying instanceof SoulBlazeEntity bl && bl.isBossMinion()) {
            count = soulAfflicted ? 5 : 3;
        } else {
            if (!SoulBurnHelper.hasSoulBurn(dying) && !SoulBurnHelper.isOnSoulFire(dying)) return;
            // Harvest floating Soul Embers (余魂微粒): regular mobs yield 1, heavy elites (40+ HP) 2, bosses (100+ HP) 3
            float maxHp = dying.getMaxHealth();
            count = maxHp >= 100.0F ? 3 : (maxHp >= 40.0F ? 2 : 1);
        }

        for (int i = 0; i < count; i++) {
            SoulEmberEntity ember = new SoulEmberEntity(level,
                    dying.getX() + (level.random.nextDouble() - 0.5) * 0.6,
                    dying.getY() + dying.getBbHeight() * 0.5,
                    dying.getZ() + (level.random.nextDouble() - 0.5) * 0.6);
            ember.setDeltaMovement(
                    (level.random.nextDouble() - 0.5) * 0.14,
                    0.12 + level.random.nextDouble() * 0.08,
                    (level.random.nextDouble() - 0.5) * 0.14
            );
            level.addFreshEntity(ember);
        }
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel sl) {
            SoulLitFireSavedData data = SoulLitFireSavedData.get(sl);
            BlockPos pos = event.getPos();
            data.unmark(pos);
            data.pruneIfNotSoulFire(sl, pos.above());
        }
    }

    @SubscribeEvent
    public static void onNeighborNotify(BlockEvent.NeighborNotifyEvent event) {
        if (event.getLevel() instanceof ServerLevel sl) {
            SoulLitFireSavedData data = SoulLitFireSavedData.get(sl);
            BlockPos pos = event.getPos();
            data.pruneIfNotSoulFire(sl, pos);
            data.pruneIfNotSoulFire(sl, pos.above());
        }
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SoulBurnHelper.syncToPlayer(player, event.getTarget());
        }
    }

    private SoulBurnEvents() {}
}
