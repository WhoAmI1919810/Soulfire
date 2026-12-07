package com.soulfire.item;

import com.soulfire.entity.SoulEmberEntity;
import com.soulfire.entity.SoulFireballEntity;
import com.soulfire.entity.SoulLanternEntity;
import com.soulfire.registry.ModDataComponents;
import com.soulfire.registry.ModEnchantments;
import com.soulfire.registry.ModItems;
import com.soulfire.soul.SoulBurnHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Soul Staff (招魂权杖):
 * - When paired with a Soul-Catching Lantern in the left hand (OFF_HAND):
 *     * Mirrors a live-synced charge bar matching the offhand lantern (cyan when active, dim slate-blue when deployed).
 *     * If offhand lantern is NOT deployed:
 *         - Aiming at a block + Right-Click: deploys the offhand lantern onto that block!
 *         - Aiming at air + Right-Click: spends 4 charges from the offhand lantern to fire a faster Soul Fireball
 *           (cannot fire if the offhand lantern is empty / has fewer than 4 charges!).
 *         - Shift + Right-Click: detonates Soul Burst within 9m + vacuums Soul Embers within 10m.
 *     * If offhand lantern IS deployed (disabled):
 *         - Cannot fire Soul Fireballs; plain Right-Click directly detonates Soul Burst!
 * - Without an offhand Soul Lantern:
 *     * Right-Click: fires a standard Soul Fireball (40t CD, 2 durability).
 *     * Shift + Right-Click: detonates Soul Burst (base 8s / 160t CD, -1t per 1 damage dealt, min 2s / 40t).
 */
public class SoulStaffItem extends Item {
    public static final double BURST_RADIUS = 9.0;
    public static final double BURST_RADIUS_PER_LEVEL = 4.0; // Soul Reach I..V -> 13 / 17 / 21 / 25 / 29 blocks
    public static final double VACUUM_RADIUS = 10.0;
    public static final int BASE_FIREBALL_COOLDOWN = 40;
    public static final int LANTERN_FUELED_COOLDOWN = 24;
    public static final int BASE_BURST_COOLDOWN = 160; // 8 seconds default
    public static final int MIN_BURST_COOLDOWN = 40;   // 2 seconds minimum
    public static final int COOLDOWN_REDUCTION_PER_DAMAGE = 1; // -1 tick per 1 damage dealt
    public static final int VACUUM_ONLY_COOLDOWN = 20;
    public static final float SOUL_ECHO_CHANCE_PER_LEVEL = 0.03F; // Soul Echo I..III -> 3% / 6% / 9%
    public static final float SOUL_ECHO_MAX_CHANCE = 0.09F;

    private static final int DEPLOYED_BAR_OFFSET = 100;

    public SoulStaffItem(Properties properties) {
        super(properties);
    }

    private static int getEnchantmentLevel(ItemStack stack, ResourceKey<Enchantment> key) {
        if (stack.isEmpty()) return 0;
        ItemEnchantments enchants = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        if (enchants.isEmpty()) return 0;
        for (var entry : enchants.entrySet()) {
            if (entry.getKey().is(key)) {
                return entry.getIntValue();
            }
        }
        return 0;
    }

    /** Returns the level of {@code soulfire:soul_reach} on this staff (0..5), safe on both client and server. */
    public static int getSoulReachLevel(ItemStack stack) {
        return getEnchantmentLevel(stack, ModEnchantments.SOUL_REACH);
    }

    /** Returns the level of {@code soulfire:soul_kindle} on this staff (0..2): bonus Soul Burn stacks applied. */
    public static int getSoulKindleLevel(ItemStack stack) {
        return Math.min(2, getEnchantmentLevel(stack, ModEnchantments.SOUL_KINDLE));
    }

    /** Returns the highest {@code soulfire:soul_kindle} level held in either hand on a Soul Staff (0..2). */
    public static int getHeldSoulKindleLevel(@Nullable LivingEntity holder) {
        if (holder == null) return 0;
        ItemStack main = holder.getMainHandItem();
        ItemStack off = holder.getOffhandItem();
        int mainLvl = main.getItem() instanceof SoulStaffItem ? getSoulKindleLevel(main) : 0;
        int offLvl = off.getItem() instanceof SoulStaffItem ? getSoulKindleLevel(off) : 0;
        return Math.max(mainLvl, offLvl);
    }

    /** Returns the level of {@code soulfire:soul_echo} on this staff (0..3). */
    public static int getSoulEchoLevel(ItemStack stack) {
        return getEnchantmentLevel(stack, ModEnchantments.SOUL_ECHO);
    }

    /** Returns the probability (0.0 .. 0.09) that casting Soul Burst incurs zero cooldown. */
    public static float getSoulEchoChance(ItemStack stack) {
        int lvl = getSoulEchoLevel(stack);
        if (lvl <= 0) return 0.0F;
        return Math.min(SOUL_ECHO_MAX_CHANCE, lvl * SOUL_ECHO_CHANCE_PER_LEVEL);
    }

    /** Returns the level of {@code soulfire:lantern_nova} on this staff (0..1). */
    public static int getLanternNovaLevel(ItemStack stack) {
        return getEnchantmentLevel(stack, ModEnchantments.LANTERN_NOVA);
    }

    /** Returns the effective Soul Burst trigger radius ({@code 9 + 4 * level} blocks). */
    public static double getBurstRadius(ItemStack stack) {
        return BURST_RADIUS + getSoulReachLevel(stack) * BURST_RADIUS_PER_LEVEL;
    }

    private static String formatRadius(double radius) {
        int rounded = (int) Math.round(radius);
        return Math.abs(radius - rounded) < 1e-4 ? Integer.toString(rounded) : String.format("%.1f", radius);
    }

    /** Synchronizes the Staff's mirrored charge bar component whenever the player holds a Soul Lantern in their left hand (OFF_HAND). */
    public static void syncBarFromOffhand(ItemStack staffStack, Player player) {
        if (!staffStack.is(ModItems.SOUL_STAFF.get())) return;
        ItemStack offhand = player.getOffhandItem();
        if (offhand.is(ModItems.SOUL_LANTERN_ITEM.get())) {
            int charges = SoulLanternItem.getCharges(offhand);
            int encoded = SoulLanternItem.isDeployed(offhand) ? (DEPLOYED_BAR_OFFSET + charges) : charges;
            Integer cur = staffStack.get(ModDataComponents.STAFF_LANTERN_BAR.get());
            if (cur == null || cur != encoded) {
                staffStack.set(ModDataComponents.STAFF_LANTERN_BAR.get(), encoded);
            }
        } else if (staffStack.has(ModDataComponents.STAFF_LANTERN_BAR.get())) {
            staffStack.remove(ModDataComponents.STAFF_LANTERN_BAR.get());
        }
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        if (level.isClientSide || !(entity instanceof Player player)) return;
        syncBarFromOffhand(stack, player);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || context.getHand() != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        ItemStack offhand = player.getOffhandItem();
        if (!offhand.is(ModItems.SOUL_LANTERN_ITEM.get())) {
            return InteractionResult.PASS;
        }

        // Shift+Right-Click always triggers Soul Burst (handled by use() after returning PASS)
        if (player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }

        // If offhand lantern is already deployed, plain Right-Click directly triggers Soul Burst (fall through to use())!
        if (SoulLanternItem.isDeployed(offhand)) {
            return InteractionResult.PASS;
        }

        // Dual-wielding right-hand Staff + active left-hand Lantern aimed at a block -> deploy the offhand Lantern!
        if (!player.getAbilities().instabuild && SoulLanternItem.getCharges(offhand) <= 0) {
            if (!context.getLevel().isClientSide) {
                player.displayClientMessage(Component.translatable("message.soulfire.staff_lantern_deploy_empty")
                        .withStyle(ChatFormatting.GRAY), true);
            }
            return InteractionResult.FAIL;
        }
        InteractionResult res = SoulLanternItem.tryDeployOnBlock(
                context.getLevel(),
                player,
                offhand,
                context.getClickedPos(),
                context.getClickedFace(),
                false
        );
        if (res.consumesAction() && !context.getLevel().isClientSide) {
            syncBarFromOffhand(context.getItemInHand(), player);
            // Brief cooldown prevents accidentally firing Soul Burst on the very next held tick right after placing
            player.getCooldowns().addCooldown(this, 8);
        }
        return res;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel sl)) {
            return InteractionResultHolder.success(stack);
        }
        return triggerBurstAndVacuum(sl, player, hand, stack);
    }

    /**
     * Returns true when the player is holding an active (un-deployed) {@link SoulLanternItem} in their offhand,
     * which is required for the {@link SoulStaffItem} to launch Soul Fireballs.
     */
    public static boolean hasReadyOffhandLantern(Player player) {
        ItemStack offhand = player.getOffhandItem();
        return offhand.is(ModItems.SOUL_LANTERN_ITEM.get()) && !SoulLanternItem.isDeployed(offhand);
    }

    /**
     * Left-click fireball attack for {@link SoulStaffItem} (main hand).
     * Requires BOTH a mainhand Soul Staff AND an un-deployed offhand Soul Lantern; spends 4 offhand embers
     * (1.2s CD, 1 durability). Neither a lone Staff nor a lone Lantern can fire Soul Fireballs.
     */
    public static boolean tryFireballLeftClick(ServerLevel sl, Player player, ItemStack stack) {
        if (!stack.is(ModItems.SOUL_STAFF.get()) || player.isSpectator() || !player.isAlive()) {
            return false;
        }
        if (!hasReadyOffhandLantern(player)) {
            return false;
        }
        Item staffItem = stack.getItem();
        if (player.getCooldowns().isOnCooldown(staffItem)) {
            return false;
        }

        ItemStack offhand = player.getOffhandItem();
        boolean creative = player.getAbilities().instabuild;
        int charges = SoulLanternItem.getCharges(offhand);
        if (!creative && charges < SoulLanternItem.FIREBALL_CHARGE_COST) {
            sl.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                    SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.3F, 1.55F);
            return false;
        }

        launchFireball(sl, player, stack);
        if (!creative) {
            SoulLanternItem.addCharges(offhand, -SoulLanternItem.FIREBALL_CHARGE_COST);
            syncBarFromOffhand(stack, player);
            stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(InteractionHand.MAIN_HAND));
        }
        player.getCooldowns().addCooldown(staffItem, LANTERN_FUELED_COOLDOWN);
        player.swing(InteractionHand.MAIN_HAND, true);
        return true;
    }

    private static void launchFireball(ServerLevel sl, Player player, ItemStack staffStack) {
        Vec3 look = player.getLookAngle();
        SoulFireballEntity fireball = new SoulFireballEntity(sl, player, look);
        fireball.setBonusSoulBurnStacks(getSoulKindleLevel(staffStack));
        fireball.setPos(player.getX() + look.x * 0.55, player.getEyeY() - 0.1 + look.y * 0.55, player.getZ() + look.z * 0.55);
        sl.addFreshEntity(fireball);
        sl.playSound(null, player.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 0.9F, 1.45F);
        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                player.getX() + look.x * 0.8, player.getEyeY() - 0.1 + look.y * 0.8, player.getZ() + look.z * 0.8,
                8, 0.15, 0.15, 0.15, 0.03);
    }

    private InteractionResultHolder<ItemStack> triggerBurstAndVacuum(ServerLevel sl, Player player, InteractionHand hand, ItemStack stack) {
        double burstRadius = getBurstRadius(stack);
        AABB burstBox = player.getBoundingBox().inflate(burstRadius);
        double burstRadiusSqr = burstRadius * burstRadius;
        List<LivingEntity> burningTargets = sl.getEntitiesOfClass(LivingEntity.class, burstBox,
                e -> e != player && e.isAlive() && !e.isAlliedTo(player)
                        && e.distanceToSqr(player) <= burstRadiusSqr
                        && SoulBurnHelper.hasSoulBurn(e)
                        && player.hasLineOfSight(e));
        // Detonate highest-stacked Soul Burn targets first
        if (burningTargets.size() > 1) {
            burningTargets.sort(Comparator
                    .comparingInt((LivingEntity e) -> SoulBurnHelper.getSoulBurnLevel(e)).reversed()
                    .thenComparingDouble(e -> e.distanceToSqr(player)));
        }

        int bursts = 0;
        float totalDamageDealt = 0.0F;
        for (LivingEntity target : burningTargets) {
            float dealt = SoulBurnHelper.triggerSoulBurstWithDamage(target, player, player);
            if (dealt >= 0.0F) {
                bursts++;
                totalDamageDealt += dealt;
            }
        }

        // Lantern Nova (灯爆 I): when Soul Burst fires while a deployed lantern is active, detonate it once
        // (TNT-equivalent non-destructive blast) & refill it to full 32/32 once per deployment; damage counts as Soul Burst damage!
        if (bursts > 0 && getLanternNovaLevel(stack) > 0) {
            SoulLanternEntity activeLantern = findActiveDeployedLantern(sl, player);
            if (activeLantern != null) {
                totalDamageDealt += activeLantern.triggerNovaExplosion(sl, player);
                syncBarFromOffhand(stack, player);
            }
        }

        // Pull nearby Soul Embers toward player (10m)
        AABB vacuumBox = player.getBoundingBox().inflate(VACUUM_RADIUS);
        List<SoulEmberEntity> embers = sl.getEntitiesOfClass(SoulEmberEntity.class, vacuumBox);
        for (SoulEmberEntity ember : embers) {
            Vec3 pull = player.getEyePosition().subtract(ember.position()).normalize().scale(0.45);
            ember.setDeltaMovement(pull);
        }

        if (bursts > 0 || !embers.isEmpty()) {
            sl.playSound(null, player.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.1F, 1.15F);
            sl.sendParticles(ParticleTypes.SOUL, player.getX(), player.getY() + 1.0, player.getZ(),
                    16, 0.5, 0.5, 0.5, 0.06);
            if (!player.getAbilities().instabuild) {
                stack.hurtAndBreak(Math.max(1, bursts), player, LivingEntity.getSlotForHand(hand));
            }
            int cooldown;
            if (bursts > 0) {
                float echoChance = getSoulEchoChance(stack);
                boolean resetCooldown = echoChance > 0.0F && sl.random.nextFloat() < echoChance;
                if (resetCooldown) {
                    cooldown = 0;
                    sl.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                            SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.25F, 1.85F);
                    sl.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                            SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.75F, 1.55F);
                    sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, player.getX(), player.getY() + 1.1, player.getZ(),
                            14, 0.45, 0.45, 0.45, 0.08);
                    sl.sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY() + 1.2, player.getZ(),
                            18, 0.55, 0.5, 0.55, 0.15);
                } else {
                    int reduction = Math.round(totalDamageDealt * COOLDOWN_REDUCTION_PER_DAMAGE);
                    cooldown = Math.max(MIN_BURST_COOLDOWN, BASE_BURST_COOLDOWN - reduction);
                }
                player.displayClientMessage(Component.translatable(
                        "message.soulfire.staff_burst_feedback",
                        String.format("%.1f", totalDamageDealt),
                        String.format("%.1f", cooldown / 20.0F)
                ).withStyle(ChatFormatting.AQUA), true);
            } else {
                cooldown = VACUUM_ONLY_COOLDOWN;
            }
            if (cooldown > 0) {
                player.getCooldowns().addCooldown(this, cooldown);
            }
            return InteractionResultHolder.consume(stack);
        } else {
            player.displayClientMessage(Component.translatable(
                            "message.soulfire.staff_no_targets", formatRadius(burstRadius))
                    .withStyle(ChatFormatting.GRAY), true);
            return InteractionResultHolder.fail(stack);
        }
    }

    /**
     * Resolves the player's currently active deployed {@link SoulLanternEntity} in this dimension:
     * prefers the offhand-linked lantern, then any other inventory-linked lantern (nearest),
     * then falls back to the nearest owned active lantern within {@link SoulLanternEntity#MAX_OWNER_DISTANCE}.
     */
    @Nullable
    private static SoulLanternEntity findActiveDeployedLantern(ServerLevel sl, Player player) {
        ItemStack offhand = player.getOffhandItem();
        if (offhand.is(ModItems.SOUL_LANTERN_ITEM.get())) {
            UUID offId = SoulLanternItem.getDeployedId(offhand);
            if (offId != null && sl.getEntity(offId) instanceof SoulLanternEntity lantern
                    && lantern.isAlive() && !lantern.isFinished()) {
                return lantern;
            }
        }

        Set<UUID> seen = new HashSet<>();
        SoulLanternEntity best = null;
        double bestDistSqr = Double.MAX_VALUE;
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack candidate = inv.getItem(i);
            if (!candidate.is(ModItems.SOUL_LANTERN_ITEM.get())) continue;
            UUID id = SoulLanternItem.getDeployedId(candidate);
            if (id == null || !seen.add(id)) continue;
            if (sl.getEntity(id) instanceof SoulLanternEntity lantern
                    && lantern.isAlive() && !lantern.isFinished()) {
                double d = lantern.distanceToSqr(player);
                if (d < bestDistSqr) {
                    bestDistSqr = d;
                    best = lantern;
                }
            }
        }
        if (best != null) return best;

        if (player.containerMenu != null) {
            ItemStack carried = player.containerMenu.getCarried();
            if (carried.is(ModItems.SOUL_LANTERN_ITEM.get())) {
                UUID id = SoulLanternItem.getDeployedId(carried);
                if (id != null && sl.getEntity(id) instanceof SoulLanternEntity lantern
                        && lantern.isAlive() && !lantern.isFinished()) {
                    return lantern;
                }
            }
        }

        double maxDist = SoulLanternEntity.MAX_OWNER_DISTANCE;
        AABB search = player.getBoundingBox().inflate(maxDist);
        UUID ownerId = player.getUUID();
        List<SoulLanternEntity> owned = sl.getEntitiesOfClass(SoulLanternEntity.class, search,
                l -> l.isAlive() && !l.isFinished() && ownerId.equals(l.getOwnerUuid())
                        && l.distanceToSqr(player) <= maxDist * maxDist);
        if (owned.isEmpty()) return null;
        owned.sort(Comparator.comparingDouble(l -> l.distanceToSqr(player)));
        return owned.getFirst();
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        Integer synced = stack.get(ModDataComponents.STAFF_LANTERN_BAR.get());
        if (synced != null && synced >= 0) {
            return true;
        }
        return super.isBarVisible(stack);
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        Integer synced = stack.get(ModDataComponents.STAFF_LANTERN_BAR.get());
        if (synced != null && synced >= 0) {
            int charges = synced >= DEPLOYED_BAR_OFFSET ? (synced - DEPLOYED_BAR_OFFSET) : synced;
            return Math.round((float) charges * 13.0F / (float) SoulLanternItem.MAX_CHARGES);
        }
        return super.getBarWidth(stack);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        Integer synced = stack.get(ModDataComponents.STAFF_LANTERN_BAR.get());
        if (synced != null && synced >= 0) {
            return synced >= DEPLOYED_BAR_OFFSET ? 0x7B8AA8 : 0x49F0FF;
        }
        return super.getBarColor(stack);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !oldStack.is(newStack.getItem());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int reachLevel = getSoulReachLevel(stack);
        double burstRadius = getBurstRadius(stack);
        String radiusText = formatRadius(burstRadius);
        String radiusDetail = reachLevel > 0
                ? radiusText + " (" + formatRadius(BURST_RADIUS) + "+" + formatRadius(reachLevel * BURST_RADIUS_PER_LEVEL) + ")"
                : radiusText;

        Integer synced = stack.get(ModDataComponents.STAFF_LANTERN_BAR.get());
        boolean hasSynced = synced != null && synced >= 0;
        boolean deployed = hasSynced && synced >= DEPLOYED_BAR_OFFSET;

        if (hasSynced) {
            int charges = deployed ? (synced - DEPLOYED_BAR_OFFSET) : synced;
            tooltip.add(Component.translatable(
                    deployed ? "tooltip.soulfire.soul_staff.synced_deployed" : "tooltip.soulfire.soul_staff.synced_active",
                    charges, SoulLanternItem.MAX_CHARGES
            ).withStyle(deployed ? ChatFormatting.GRAY : ChatFormatting.AQUA));
        }

        tooltip.add(Component.translatable(
                deployed ? "tooltip.soulfire.soul_staff.current_trigger_deployed" : "tooltip.soulfire.soul_staff.current_trigger_shift",
                radiusDetail
        ).withStyle(ChatFormatting.LIGHT_PURPLE));

        if (flag.hasShiftDown() || flag.shouldDisplayAllInformation()) {
            tooltip.add(Component.translatable("tooltip.soulfire.soul_staff.burst", radiusText)
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
            tooltip.add(Component.translatable("tooltip.soulfire.soul_staff.mode_single")
                    .withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.translatable("tooltip.soulfire.soul_staff.mode_dual_active")
                    .withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.translatable("tooltip.soulfire.soul_staff.mode_dual_deployed")
                    .withStyle(ChatFormatting.AQUA));
        } else {
            tooltip.add(Component.translatable("tooltip.soulfire.hold_shift",
                    Component.literal("Shift").withStyle(ChatFormatting.AQUA))
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
