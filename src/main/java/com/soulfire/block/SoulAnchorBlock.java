package com.soulfire.block;

import com.mojang.serialization.MapCodec;
import com.soulfire.item.SoulLanternItem;
import com.soulfire.registry.ModBlockEntities;
import com.soulfire.registry.ModItems;
import com.soulfire.soul.SoulAnchorSavedData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Soul Anchor (泣魂碑 / 保魂锚) — SM-2 block implementation.
 * Safe in ALL dimensions (never explodes), stores cross-dimension death drops & 70% XP.
 */
public class SoulAnchorBlock extends BaseEntityBlock {
    public static final MapCodec<SoulAnchorBlock> CODEC = simpleCodec(SoulAnchorBlock::new);
    public static final IntegerProperty CHARGES = IntegerProperty.create("charges", 0, 4);
    public static final BooleanProperty HAS_SOUL = BooleanProperty.create("has_soul");
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 14, 16);

    public SoulAnchorBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(CHARGES, 0)
                .setValue(HAS_SOUL, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CHARGES, HAS_SOUL);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SoulAnchorBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return createTickerHelper(type, ModBlockEntities.SOUL_ANCHOR.get(), SoulAnchorBlockEntity::serverTick);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        int currentCharges = state.getValue(CHARGES);

        // 1. Charge with Soul Blaze Powder (+1)
        if (stack.is(ModItems.SOUL_BLAZE_POWDER.get()) && currentCharges < 4) {
            if (!level.isClientSide && level instanceof ServerLevel sl) {
                addCharge(sl, pos, state, 1);
                if (!player.getAbilities().instabuild) stack.shrink(1);
                player.displayClientMessage(Component.translatable("message.soulfire.anchor_charged",
                        Math.min(4, currentCharges + 1)), true);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        // 2. Charge with Crying Soul Crystal (+2)
        if (stack.is(ModItems.CRYING_SOUL_CRYSTAL.get()) && currentCharges < 4) {
            if (!level.isClientSide && level instanceof ServerLevel sl) {
                addCharge(sl, pos, state, 2);
                if (!player.getAbilities().instabuild) stack.shrink(1);
                player.displayClientMessage(Component.translatable("message.soulfire.anchor_charged",
                        Math.min(4, currentCharges + 2)), true);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        // 3. Charge from Soul Lantern Item
        if (stack.is(ModItems.SOUL_LANTERN_ITEM.get()) && currentCharges < 4 && SoulLanternItem.getCharges(stack) > 0) {
            if (!level.isClientSide && level instanceof ServerLevel sl) {
                SoulLanternItem.addCharges(stack, -1);
                addCharge(sl, pos, state, 1);
                player.displayClientMessage(Component.translatable("message.soulfire.anchor_charged",
                        Math.min(4, currentCharges + 1)), true);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level instanceof ServerLevel sl)) return InteractionResult.CONSUME;

        SoulAnchorSavedData data = SoulAnchorSavedData.get(sl.getServer());
        GlobalPos gp = GlobalPos.of(sl.dimension(), pos);
        SoulAnchorSavedData.AnchorVault vault = data.getOrCreateVault(gp);

        // Sync initial blockstate charges into vault if freshly generated in structure
        if (vault.charges == 0 && state.getValue(CHARGES) > 0 && !vault.hasStoredSoul()) {
            vault.charges = state.getValue(CHARGES);
            data.setDirty();
        }

        // Priority A: Reclaim stored death drops & XP!
        if (vault.hasStoredSoul()) {
            int reclaimedItems = 0;
            for (ItemStack stored : vault.storedItems) {
                if (!stored.isEmpty()) {
                    ItemStack copy = stored.copy();
                    if (!player.getInventory().add(copy)) {
                        player.drop(copy, false);
                    }
                    reclaimedItems++;
                }
            }
            vault.storedItems.clear();
            if (vault.storedXp > 0) {
                player.giveExperiencePoints(vault.storedXp);
                vault.storedXp = 0;
            }
            data.setDirty();

            sl.setBlock(pos, state.setValue(CHARGES, vault.charges).setValue(HAS_SOUL, false), 3);
            sl.playSound(null, pos, SoundEvents.SOUL_ESCAPE.value(), SoundSource.BLOCKS, 1.1F, 1.25F);
            sl.sendParticles(ParticleTypes.SOUL, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                    24, 0.35, 0.45, 0.35, 0.06);
            player.displayClientMessage(Component.translatable("message.soulfire.anchor_reclaimed", reclaimedItems)
                    .withStyle(ChatFormatting.AQUA), true);
            return InteractionResult.CONSUME;
        }

        // Priority B: Bind player to this Soul Anchor (works across ALL dimensions — never explodes!)
        if (vault.charges <= 0) {
            player.displayClientMessage(Component.translatable("message.soulfire.anchor_needs_charge")
                    .withStyle(ChatFormatting.LIGHT_PURPLE), true);
            return InteractionResult.CONSUME;
        }

        data.bindPlayer(player.getUUID(), gp);
        sl.playSound(null, pos, SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, SoundSource.BLOCKS, 1.0F, 1.25F);
        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                16, 0.3, 0.3, 0.3, 0.04);
        player.displayClientMessage(Component.translatable("message.soulfire.anchor_bound", vault.charges)
                .withStyle(ChatFormatting.AQUA), true);
        return InteractionResult.CONSUME;
    }

    public static void addCharge(ServerLevel level, BlockPos pos, BlockState state, int delta) {
        SoulAnchorSavedData data = SoulAnchorSavedData.get(level.getServer());
        GlobalPos gp = GlobalPos.of(level.dimension(), pos);
        SoulAnchorSavedData.AnchorVault vault = data.getOrCreateVault(gp);
        int base = Math.max(vault.charges, state.getValue(CHARGES));
        int next = Math.min(4, Math.max(0, base + delta));
        vault.charges = next;
        data.setDirty();
        level.setBlock(pos, state.setValue(CHARGES, next).setValue(HAS_SOUL, vault.hasStoredSoul()), 3);
        level.playSound(null, pos, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 1.0F, 1.25F);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                14, 0.3, 0.25, 0.3, 0.03);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel sl) {
            SoulAnchorSavedData data = SoulAnchorSavedData.get(sl.getServer());
            SoulAnchorSavedData.AnchorVault removed = data.removeVault(GlobalPos.of(sl.dimension(), pos));
            if (removed != null) {
                for (ItemStack stack : removed.storedItems) {
                    if (!stack.isEmpty()) {
                        sl.addFreshEntity(new ItemEntity(sl, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, stack));
                    }
                }
                if (removed.storedXp > 0) {
                    ExperienceOrb.award(sl, pos.getCenter(), removed.storedXp);
                }
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        int charges = state.getValue(CHARGES);
        boolean hasSoul = state.getValue(HAS_SOUL);
        if (hasSoul) {
            level.addParticle(ParticleTypes.SOUL,
                    pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.4,
                    pos.getY() + 1.05,
                    pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.4,
                    0, 0.04, 0);
            level.addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                    pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.5,
                    pos.getY() + 0.95,
                    pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.5,
                    0, 0.02, 0);
        } else if (charges > 0 && random.nextInt(5 - charges) == 0) {
            level.addParticle(ParticleTypes.DRIPPING_OBSIDIAN_TEAR,
                    pos.getX() + 0.2 + random.nextDouble() * 0.6,
                    pos.getY() + 0.8,
                    pos.getZ() + 0.2 + random.nextDouble() * 0.6,
                    0, 0, 0);
        }
    }
}
