package com.soulfire.soul;

import com.soulfire.SoulfireMod;
import com.soulfire.block.SoulBrazierBlock;
import com.soulfire.registry.ModAttachments;
import com.soulfire.registry.ModBlocks;
import com.soulfire.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;

/**
 * Runtime FSM driver for SM-3:
 * 1) Arrow-through-Soul-Fire (魂火穿箭)
 * 2) Cold-flame ItemEntity protection & 40-tick Throw-Into-Soul-Fire Infusion (丢物淬魂)
 * 3) Bounded natural Crying Obsidian -> Soul Fire tear catalysis (紫泪淬火)
 */
@EventBusSubscriber(modid = SoulfireMod.MOD_ID)
public final class SoulWorldInfusionHandler {
    private static final int INFUSION_TICKS = 40;
    private static final int NATURAL_CATALYSIS_GOAL = 6; // 6 checks * 40t = 240t (12s)
    private static final Map<BlockPos, Integer> NATURAL_CATALYSIS_PROGRESS = new HashMap<>();

    @SubscribeEvent
    public static void onEntityInvulnerabilityCheck(EntityInvulnerabilityCheckEvent event) {
        if (!(event.getEntity() instanceof ItemEntity item)) return;
        if (!event.getSource().is(DamageTypeTags.IS_FIRE)) return;
        // Lava still burns items; only Soul Fire / Soul Brazier fire damage is cold & item-safe!
        if (event.getSource().is(net.minecraft.world.damagesource.DamageTypes.LAVA)) return;

        if (isInsideColdSoulFlame(item.level(), item.blockPosition())
                || (item.hasData(ModAttachments.ITEM_INFUSION.get())
                && item.getData(ModAttachments.ITEM_INFUSION.get()).getGraceTicks() > 0)) {
            event.setInvulnerable(true);
            item.clearFire();
        }
    }

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        Entity entity = event.getEntity();
        if (entity.level().isClientSide) return;

        // 1. Arrow-through-Soul-Fire (魂火穿箭)
        if (entity instanceof AbstractArrow arrow && !arrow.isNoPhysics()) {
            if (!SoulBurnHelper.isSoulArrow(arrow)) {
                BlockPos pos = arrow.blockPosition();
                BlockPos ahead = BlockPos.containing(arrow.position().add(arrow.getDeltaMovement().scale(0.5)));
                if (isSoulFireSource(arrow.level(), pos) || isSoulFireSource(arrow.level(), ahead)) {
                    SoulBurnHelper.markSoulArrow(arrow);
                    arrow.level().playSound(null, pos, SoundEvents.SOUL_ESCAPE.value(), SoundSource.NEUTRAL, 0.65F, 1.5F);
                }
            } else if (arrow.level() instanceof ServerLevel sl && arrow.tickCount % 2 == 0) {
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, arrow.getX(), arrow.getY(), arrow.getZ(), 1, 0, 0, 0, 0.01);
            }
            return;
        }

        // 2. Throw-Into-Soul-Fire Infusion (丢物淬魂)
        if (entity instanceof ItemEntity item && item.isAlive() && item.level() instanceof ServerLevel sl) {
            ItemInfusionData data = item.getData(ModAttachments.ITEM_INFUSION.get());
            if (data.getGraceTicks() > 0) {
                data.setGraceTicks(data.getGraceTicks() - 1);
            }

            if (item.tickCount % 2 != 0 && data.getProgressTicks() == 0) return;

            boolean validFire = isInfusionFire(sl, item.blockPosition());
            Optional<ItemStack> resultOpt = validFire ? SoulInfusionRecipes.findResult(item.getItem()) : Optional.empty();

            if (resultOpt.isEmpty()) {
                if (data.getProgressTicks() > 0) {
                    data.setProgressTicks(0);
                }
                return;
            }

            // INFUSING state
            item.clearFire();
            int next = data.getProgressTicks() + 1;
            data.setProgressTicks(next);

            // Gentle hover bob + cyan spiral particles
            Vec3 vel = item.getDeltaMovement();
            item.setDeltaMovement(vel.x * 0.75, Math.min(0.05, vel.y * 0.6 + 0.018), vel.z * 0.75);
            if (next % 4 == 0) {
                double angle = next * 0.45;
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                        item.getX() + Math.cos(angle) * 0.25,
                        item.getY() + 0.2,
                        item.getZ() + Math.sin(angle) * 0.25,
                        1, 0, 0.03, 0, 0.01);
            }

            // COMPLETE transition at 40 ticks
            if (next >= INFUSION_TICKS) {
                item.setItem(resultOpt.get());
                data.setProgressTicks(0);
                data.setGraceTicks(60);
                item.setDeltaMovement(0, 0.26, 0);
                sl.playSound(null, item.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.BLOCKS, 0.9F, 1.35F);
                sl.sendParticles(ParticleTypes.SOUL, item.getX(), item.getY() + 0.25, item.getZ(), 10, 0.2, 0.2, 0.2, 0.05);
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, item.getX(), item.getY() + 0.25, item.getZ(), 14, 0.25, 0.2, 0.25, 0.06);
            }
        }
    }

    /**
     * Bounded natural world discovery for Purple Tear Catalysis (紫泪淬火):
     * Crying Obsidian suspended 1..3 blocks directly above natural Soul Fire on Soul Soil
     * gradually crystallizes a Crying Soul Crystal. (SoulBrazierBlockEntity handles the deterministic
     * hopper-automatable version!)
     */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.tickCount % 40 != 0) return;
        ServerLevel level = player.serverLevel();

        BlockPos center = player.blockPosition();
        // Tiny bounded check (radius 6x4x6)
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-6, -3, -6), center.offset(6, 3, 6))) {
            if (!level.getBlockState(pos).is(Blocks.SOUL_FIRE)) continue;
            if (!level.getBlockState(pos.below()).is(Blocks.SOUL_SOIL)) continue;

            BlockPos cryingPos = findCryingObsidianAbove(level, pos);
            if (cryingPos == null) continue;

            BlockPos key = pos.immutable();
            int prog = NATURAL_CATALYSIS_PROGRESS.getOrDefault(key, 0) + 1;
            level.sendParticles(ParticleTypes.DRIPPING_OBSIDIAN_TEAR,
                    cryingPos.getX() + 0.5, cryingPos.getY() - 0.05, cryingPos.getZ() + 0.5,
                    3, 0.15, 0.0, 0.15, 0.0);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5,
                    4, 0.2, 0.2, 0.2, 0.02);

            if (prog >= NATURAL_CATALYSIS_GOAL) {
                NATURAL_CATALYSIS_PROGRESS.remove(key);
                ItemEntity crystal = new ItemEntity(level,
                        pos.getX() + 0.5, pos.getY() + 0.65, pos.getZ() + 0.5,
                        new ItemStack(ModItems.CRYING_SOUL_CRYSTAL.get()));
                crystal.setDeltaMovement(0, 0.25, 0);
                crystal.getData(ModAttachments.ITEM_INFUSION.get()).setGraceTicks(100);
                level.addFreshEntity(crystal);
                level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 1.3F);
                level.sendParticles(ParticleTypes.SOUL, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                        12, 0.25, 0.25, 0.25, 0.04);
            } else {
                NATURAL_CATALYSIS_PROGRESS.put(key, prog);
            }
        }

        // Bound map size safely
        if (NATURAL_CATALYSIS_PROGRESS.size() > 64) {
            Iterator<BlockPos> it = NATURAL_CATALYSIS_PROGRESS.keySet().iterator();
            for (int i = 0; i < 32 && it.hasNext(); i++) {
                it.next();
                it.remove();
            }
        }
    }

    public static BlockPos findCryingObsidianAbove(Level level, BlockPos firePos) {
        for (int dy = 1; dy <= 3; dy++) {
            BlockPos check = firePos.above(dy);
            BlockState state = level.getBlockState(check);
            if (state.is(Blocks.CRYING_OBSIDIAN)) {
                return check;
            }
            if (!state.isAir() && !state.is(Blocks.SOUL_FIRE)) {
                return null;
            }
        }
        return null;
    }

    private static boolean isSoulFireSource(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.is(Blocks.SOUL_FIRE)) return true;
        return state.is(ModBlocks.SOUL_BRAZIER.get()) && state.getValue(SoulBrazierBlock.LIT);
    }

    private static boolean isInsideColdSoulFlame(Level level, BlockPos pos) {
        return isSoulFireSource(level, pos) || isSoulFireSource(level, pos.below());
    }

    private static boolean isInfusionFire(Level level, BlockPos pos) {
        BlockState here = level.getBlockState(pos);
        if (here.is(Blocks.SOUL_FIRE) && level.getBlockState(pos.below()).is(Blocks.SOUL_SOIL)) {
            return true;
        }
        if (here.is(ModBlocks.SOUL_BRAZIER.get()) && here.getValue(SoulBrazierBlock.LIT)) {
            return true;
        }
        BlockState below = level.getBlockState(pos.below());
        return below.is(ModBlocks.SOUL_BRAZIER.get()) && below.getValue(SoulBrazierBlock.LIT);
    }

    private SoulWorldInfusionHandler() {}
}
