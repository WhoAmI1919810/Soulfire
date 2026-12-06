package com.soulfire.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Soul Runed Obsidian (流泪魂纹黑曜石): architectural glowing obsidian switching
 * between crying-purple runes and blazing cyan soulfire runes via Redstone or Shift+Right-Click.
 */
public class SoulRunedObsidianBlock extends Block {
    public static final BooleanProperty ACTIVATED = BooleanProperty.create("activated");

    public SoulRunedObsidianBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(ACTIVATED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVATED);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(ACTIVATED, context.getLevel().hasNeighborSignal(context.getClickedPos()));
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock,
                                   BlockPos neighborPos, boolean movedByPiston) {
        if (level.isClientSide) return;
        boolean powered = level.hasNeighborSignal(pos);
        if (powered != state.getValue(ACTIVATED)) {
            level.setBlock(pos, state.setValue(ACTIVATED, powered), 3);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown()) return InteractionResult.PASS;
        if (!level.isClientSide && !level.hasNeighborSignal(pos)) {
            level.setBlock(pos, state.cycle(ACTIVATED), 3);
            level.playSound(null, pos, SoundEvents.SOUL_ESCAPE.value(), SoundSource.BLOCKS, 0.7F, 1.3F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(6) != 0) return;
        var particle = state.getValue(ACTIVATED) ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.DRIPPING_OBSIDIAN_TEAR;
        level.addParticle(particle,
                pos.getX() + random.nextDouble(),
                pos.getY() + (state.getValue(ACTIVATED) ? 1.05 : -0.05),
                pos.getZ() + random.nextDouble(),
                0, state.getValue(ACTIVATED) ? 0.015 : 0.0, 0);
    }
}
