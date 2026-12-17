package com.soulfire.soul;

import com.soulfire.SoulfireMod;
import com.soulfire.block.SoulBrazierBlock;
import com.soulfire.entity.SoulLanternEntity;
import com.soulfire.item.SoulLanternItem;
import com.soulfire.registry.ModBlocks;
import com.soulfire.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Runtime FSM driver for SM-3:
 * 1) Arrow-through-Soul-Fire (魂火穿箭)
 * 2) Bounded natural Crying Obsidian -> Soul Fire tear catalysis (紫泪淬火)
 */
@EventBusSubscriber(modid = SoulfireMod.MOD_ID)
public final class SoulWorldInfusionHandler {
    private static final int NATURAL_CATALYSIS_GOAL = 30; // 30 checks * 30t = 900t (45s)
    public static final float CRYING_OBSIDIAN_DEPLETE_CHANCE = 0.75F;
    private static final Map<GlobalPos, Integer> NATURAL_CATALYSIS_PROGRESS = new HashMap<>();

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        NATURAL_CATALYSIS_PROGRESS.clear();
        SoulLanternItem.clearRuntimeCaches();
        SoulLanternEntity.clearActiveRegistry();
    }

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        Entity entity = event.getEntity();
        if (entity.level().isClientSide) return;

        // Thrown Trident with Soul Aspect: trail blue Soul Fire flames in flight
        if (entity instanceof net.minecraft.world.entity.projectile.ThrownTrident trident) {
            if (trident.level() instanceof ServerLevel sl
                    && trident.tickCount % 2 == 0
                    && trident.getDeltaMovement().lengthSqr() > 0.01
                    && com.soulfire.registry.ModEnchantments.getLevel(sl, trident.getWeaponItem(),
                            com.soulfire.registry.ModEnchantments.SOUL_ASPECT) > 0) {
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, trident.getX(), trident.getY(), trident.getZ(), 1, 0, 0, 0, 0.01);
            }
            return;
        }

        // Arrow-through-Soul-Fire (魂火穿箭)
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
        }
    }

    /**
     * Bounded natural world discovery for Purple Tear Catalysis (紫泪淬火):
     * Crying Obsidian suspended 1..3 blocks directly above natural Soul Fire on Soul Soil
     * gradually crystallizes a fire-resistant Crying Soul Crystal. (SoulBrazierBlockEntity handles the deterministic
     * hopper-automatable version!)
     */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.tickCount % 30 != 0) return;
        ServerLevel level = player.serverLevel();

        BlockPos center = player.blockPosition();
        // Tiny bounded check (radius 6x4x6)
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-6, -3, -6), center.offset(6, 3, 6))) {
            if (!level.getBlockState(pos).is(Blocks.SOUL_FIRE)) continue;
            if (!level.getBlockState(pos.below()).is(Blocks.SOUL_SOIL)) continue;

            BlockPos cryingPos = findCryingObsidianAbove(level, pos);
            if (cryingPos == null) continue;

            GlobalPos key = GlobalPos.of(level.dimension(), pos.immutable());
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
                level.addFreshEntity(crystal);
                level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 1.3F);
                level.sendParticles(ParticleTypes.SOUL, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                        12, 0.25, 0.25, 0.25, 0.04);
                maybeDepleteCryingObsidian(level, cryingPos);
            } else {
                NATURAL_CATALYSIS_PROGRESS.put(key, prog);
            }
        }

        // Bound map size safely
        if (NATURAL_CATALYSIS_PROGRESS.size() > 64) {
            Iterator<GlobalPos> it = NATURAL_CATALYSIS_PROGRESS.keySet().iterator();
            for (int i = 0; i < 32 && it.hasNext(); i++) {
                it.next();
                it.remove();
            }
        }
    }

    /**
     * Rolls a 25% chance to exhaust the catalyzing Crying Obsidian into ordinary Obsidian
     * so Purple Tear Catalysis requires ongoing resource upkeep rather than infinite free output.
     */
    public static boolean maybeDepleteCryingObsidian(ServerLevel level, BlockPos cryingPos) {
        if (!level.getBlockState(cryingPos).is(Blocks.CRYING_OBSIDIAN)) return false;
        if (level.random.nextFloat() >= CRYING_OBSIDIAN_DEPLETE_CHANCE) return false;
        level.setBlock(cryingPos, Blocks.OBSIDIAN.defaultBlockState(), 3);
        level.playSound(null, cryingPos, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 0.85F, 0.9F);
        level.sendParticles(ParticleTypes.SMOKE,
                cryingPos.getX() + 0.5, cryingPos.getY() + 0.5, cryingPos.getZ() + 0.5,
                14, 0.35, 0.35, 0.35, 0.03);
        level.sendParticles(ParticleTypes.PORTAL,
                cryingPos.getX() + 0.5, cryingPos.getY() + 0.3, cryingPos.getZ() + 0.5,
                12, 0.3, 0.3, 0.3, 0.05);
        return true;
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

    private SoulWorldInfusionHandler() {}
}
