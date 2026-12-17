package com.soulfire.item;

import com.soulfire.entity.SoulLanternEntity;
import com.soulfire.registry.ModDataComponents;
import com.soulfire.registry.ModEnchantments;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Soul Lantern Item (招魂提灯): portable soul capacitor (0..32 charges).
 * - Automatically draws and stores nearby Soul Embers while held in either hand (when not deployed).
 * - Right-Click a block with any stored Soul Embers (> 0): deploys a floating SoulLanternEntity while
 *   keeping this item locked/disabled inside the player's inventory with live remaining charge sync!
 * - When depleted or punched to recall, the entity simply dissipates (NO item drop) and unlocks this item.
 * - Right-Click in air (4+ charges): spends 4 charges to fire a Soul Fireball.
 * - Right-Click a Soul Anchor: transfers 1 charge (+1 anchor charge).
 */
public class SoulLanternItem extends Item {
    public static final int MAX_CHARGES = 32;
    public static final int FIREBALL_CHARGE_COST = 4;

    /** Final charges recorded for deployed lantern entities that finished while their linked item was outside the owner's inventory. */
    private static final Map<UUID, Integer> COMPLETED_CHARGES = new ConcurrentHashMap<>();
    /** UUIDs of unloaded lantern entities whose inventory item already unlocked (so reloading the chunk discards them cleanly). */
    private static final Set<UUID> ORPHANED_UNLOCKED_IDS = ConcurrentHashMap.newKeySet();

    private final boolean infinite;

    public SoulLanternItem(Properties properties) {
        this(properties, false);
    }

    public SoulLanternItem(Properties properties, boolean infinite) {
        super(properties);
        this.infinite = infinite;
    }

    public boolean isInfinite() {
        return infinite;
    }

    public static boolean isLantern(ItemStack stack) {
        return stack.getItem() instanceof SoulLanternItem;
    }

    public static boolean isInfinite(ItemStack stack) {
        return stack.getItem() instanceof SoulLanternItem lantern && lantern.isInfinite();
    }

    public static int getCharges(ItemStack stack) {
        if (isInfinite(stack)) return MAX_CHARGES;
        return Mth.clamp(stack.getOrDefault(ModDataComponents.SOUL_CHARGES.get(), 0), 0, MAX_CHARGES);
    }

    public static void setCharges(ItemStack stack, int value) {
        if (isInfinite(stack)) return;
        stack.set(ModDataComponents.SOUL_CHARGES.get(), Mth.clamp(value, 0, MAX_CHARGES));
    }

    public static boolean addCharges(ItemStack stack, int delta) {
        if (isInfinite(stack)) return false;
        int cur = getCharges(stack);
        int next = Mth.clamp(cur + delta, 0, MAX_CHARGES);
        if (next == cur) return false;
        stack.set(ModDataComponents.SOUL_CHARGES.get(), next);
        return true;
    }

    public static boolean isDeployed(ItemStack stack) {
        return stack.has(ModDataComponents.DEPLOYED_LANTERN_ID.get());
    }

    @Nullable
    public static UUID getDeployedId(ItemStack stack) {
        String raw = stack.get(ModDataComponents.DEPLOYED_LANTERN_ID.get());
        if (raw == null || raw.isEmpty()) return null;
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    public static void setDeployedId(ItemStack stack, UUID entityId) {
        stack.set(ModDataComponents.DEPLOYED_LANTERN_ID.get(), entityId.toString());
        COMPLETED_CHARGES.remove(entityId);
        ORPHANED_UNLOCKED_IDS.remove(entityId);
    }

    public static void clearDeployedId(ItemStack stack) {
        stack.remove(ModDataComponents.DEPLOYED_LANTERN_ID.get());
    }

    public static void recordCompleted(UUID entityId, int remainingCharges) {
        if (COMPLETED_CHARGES.size() > 512) {
            COMPLETED_CHARGES.clear();
        }
        COMPLETED_CHARGES.put(entityId, Mth.clamp(remainingCharges, 0, MAX_CHARGES));
    }

    public static boolean consumeOrphanedUnlock(UUID entityId) {
        return ORPHANED_UNLOCKED_IDS.remove(entityId);
    }

    public static void clearRuntimeCaches() {
        COMPLETED_CHARGES.clear();
        ORPHANED_UNLOCKED_IDS.clear();
    }

    /** Finds the linked lantern ItemStack inside a player's inventory (main, offhand, armor, or cursor). */
    public static ItemStack findLinkedStack(Player player, UUID entityId) {
        String target = entityId.toString();
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack candidate = inv.getItem(i);
            if (target.equals(candidate.get(ModDataComponents.DEPLOYED_LANTERN_ID.get()))) {
                return candidate;
            }
        }
        if (player.containerMenu != null) {
            ItemStack carried = player.containerMenu.getCarried();
            if (target.equals(carried.get(ModDataComponents.DEPLOYED_LANTERN_ID.get()))) {
                return carried;
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        if (level.isClientSide || !(level instanceof ServerLevel sl)) return;
        if (!isDeployed(stack)) return;
        if (entity.tickCount % 10 != 0) return;

        UUID id = getDeployedId(stack);
        if (id == null) {
            clearDeployedId(stack);
            return;
        }

        // If the deployed lantern already finished while this stack was in a chest / dropped / offline, unlock with exact final charge!
        Integer completedCharge = COMPLETED_CHARGES.remove(id);
        if (completedCharge != null) {
            setCharges(stack, completedCharge);
            clearDeployedId(stack);
            return;
        }

        // Otherwise live-sync from the active loaded entity across all server levels
        MinecraftServer server = sl.getServer();
        for (ServerLevel lvl : server.getAllLevels()) {
            Entity found = lvl.getEntity(id);
            if (found instanceof SoulLanternEntity lantern && lantern.isAlive() && !lantern.isFinished()) {
                int liveCharges = lantern.getCharges();
                if (getCharges(stack) != liveCharges) {
                    setCharges(stack, liveCharges);
                }
                return;
            }
        }

        // Login / chunk-load grace window (5s) so freshly joining players don't orphan a still-loading deployed lantern
        if (entity.tickCount < 100) {
            return;
        }

        // Entity is no longer loaded anywhere (e.g. instant teleport unloading chunk or world cleanup) -> unlock & mark orphan!
        if (ORPHANED_UNLOCKED_IDS.size() > 512) {
            ORPHANED_UNLOCKED_IDS.clear();
        }
        ORPHANED_UNLOCKED_IDS.add(id);
        clearDeployedId(stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return tryDeployOnBlock(
                context.getLevel(),
                context.getPlayer(),
                context.getItemInHand(),
                context.getClickedPos(),
                context.getClickedFace(),
                true
        );
    }

    /**
     * Shared deployment routine used both when directly right-clicking a block with the Soul Lantern
     * AND when right-clicking a block with a mainhand Soul Staff while holding a Soul Lantern in the offhand.
     */
    public static InteractionResult tryDeployOnBlock(Level level, @Nullable Player player, ItemStack lanternStack,
                                                     BlockPos clickedPos, Direction face, boolean passWhenEmpty) {
        if (isDeployed(lanternStack)) {
            return InteractionResult.FAIL;
        }

        boolean creative = player != null && player.getAbilities().instabuild;
        int charges = getCharges(lanternStack);

        if (charges <= 0 && !creative) {
            if (!passWhenEmpty) {
                if (!level.isClientSide && player != null) {
                    level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                            SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.35F, 1.5F);
                }
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        }

        BlockPos placePos = clickedPos.relative(face);
        double sx = placePos.getX() + 0.5;
        double sy = placePos.getY() + (face == Direction.DOWN ? 0.05 : 0.15);
        double sz = placePos.getZ() + 0.5;

        if (!level.isClientSide && level instanceof ServerLevel sl) {
            boolean infiniteLantern = isInfinite(lanternStack);
            int deployedCharges = (infiniteLantern || (creative && charges <= 0)) ? MAX_CHARGES : charges;
            SoulLanternEntity entity = new SoulLanternEntity(
                    sl, sx, sy, sz, deployedCharges,
                    player != null ? player.getUUID() : null
            );
            if (infiniteLantern) {
                entity.setInfinite(true);
            } else {
                int siphonLevel = ModEnchantments.getLevel(sl, lanternStack, ModEnchantments.SOUL_SIPHON);
                if (siphonLevel > 0) {
                    entity.setSiphonLevel(siphonLevel);
                }
            }
            int lureLevel = ModEnchantments.getLevel(sl, lanternStack, ModEnchantments.SOUL_LURE);
            if (lureLevel > 0) {
                entity.setSoulLure(true);
            }
            int novaEnchantLevel = ModEnchantments.getLevel(sl, lanternStack, ModEnchantments.LANTERN_NOVA);
            if (novaEnchantLevel > 0) {
                entity.setLanternNovaEnchantLevel(novaEnchantLevel);
            }
            sl.addFreshEntity(entity);

            // Keep the lantern in the player's inventory in a disabled/linked state showing live remaining charges!
            setCharges(lanternStack, deployedCharges);
            setDeployedId(lanternStack, entity.getUUID());

            sl.playSound(null, sx, sy, sz, SoundEvents.LANTERN_PLACE, SoundSource.BLOCKS, 1.0F, 1.1F);
            sl.playSound(null, sx, sy, sz, SoundEvents.SOUL_ESCAPE.value(), SoundSource.BLOCKS, 0.9F, 1.35F);
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, sx, sy + 0.4, sz, 18, 0.28, 0.28, 0.28, 0.04);
            sl.sendParticles(ParticleTypes.SOUL, sx, sy + 0.45, sz, 8, 0.25, 0.25, 0.25, 0.03);

            if (player != null) {
                player.getCooldowns().addCooldown(lanternStack.getItem(), 10);
                if (player.getOffhandItem() == lanternStack
                        && player.getMainHandItem().getItem() instanceof SoulStaffItem) {
                    SoulStaffItem.syncBarFromOffhand(player.getMainHandItem(), player);
                }
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return this.infinite || super.isFoil(stack);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !oldStack.is(newStack.getItem());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        // Soul Lantern alone cannot launch Soul Fireballs (requires wielding a Soul Staff).
        return InteractionResultHolder.pass(player.getItemInHand(hand));
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round((float) getCharges(stack) * 13.0F / (float) MAX_CHARGES);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        if (this.infinite) {
            return isDeployed(stack) ? 0x8C7AA8 : 0xD46BFF;
        }
        return isDeployed(stack) ? 0x7B8AA8 : 0x49F0FF;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (this.infinite) {
            if (isDeployed(stack)) {
                tooltip.add(Component.translatable("tooltip.soulfire.soul_lantern.charges_infinite_deployed")
                        .withStyle(ChatFormatting.GRAY));
            } else {
                tooltip.add(Component.translatable("tooltip.soulfire.soul_lantern.charges_infinite")
                        .withStyle(ChatFormatting.LIGHT_PURPLE));
            }
            if (flag.hasShiftDown() || flag.shouldDisplayAllInformation()) {
                tooltip.add(Component.translatable("tooltip.soulfire.creative_soul_lantern.desc")
                        .withStyle(ChatFormatting.AQUA));
            } else {
                tooltip.add(Component.translatable("tooltip.soulfire.hold_shift",
                        Component.literal("Shift").withStyle(ChatFormatting.AQUA))
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
            return;
        }

        if (isDeployed(stack)) {
            tooltip.add(Component.translatable("tooltip.soulfire.soul_lantern.charges_deployed", getCharges(stack), MAX_CHARGES)
                    .withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(Component.translatable("tooltip.soulfire.soul_lantern.charges", getCharges(stack), MAX_CHARGES)
                    .withStyle(ChatFormatting.AQUA));
        }
        if (flag.hasShiftDown() || flag.shouldDisplayAllInformation()) {
            tooltip.add(Component.translatable("tooltip.soulfire.soul_lantern.deploy")
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
            tooltip.add(Component.translatable("tooltip.soulfire.soul_lantern.dual")
                    .withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.translatable("tooltip.soulfire.soul_lantern.hint")
                    .withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(Component.translatable("tooltip.soulfire.hold_shift",
                    Component.literal("Shift").withStyle(ChatFormatting.AQUA))
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
