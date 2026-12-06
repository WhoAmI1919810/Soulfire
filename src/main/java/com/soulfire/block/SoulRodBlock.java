package com.soulfire.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RodBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/**
 * Soul Rod (魂焰长烛): slender glowing cyan Soul Blaze light pillar with rising soul flame wisps.
 */
public class SoulRodBlock extends RodBlock {
    public static final MapCodec<SoulRodBlock> CODEC = simpleCodec(SoulRodBlock::new);

    public SoulRodBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.UP));
    }

    @Override
    protected MapCodec<? extends RodBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction dir = context.getClickedFace();
        BlockState existing = context.getLevel().getBlockState(context.getClickedPos().relative(dir.getOpposite()));
        if (existing.is(this) && existing.getValue(FACING) == dir) {
            return defaultBlockState().setValue(FACING, dir.getOpposite());
        }
        return defaultBlockState().setValue(FACING, dir);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(3) != 0) return;
        Direction dir = state.getValue(FACING);
        double x = pos.getX() + 0.5 + dir.getStepX() * 0.35 + (random.nextDouble() - 0.5) * 0.1;
        double y = pos.getY() + 0.5 + dir.getStepY() * 0.35 + (random.nextDouble() - 0.5) * 0.1;
        double z = pos.getZ() + 0.5 + dir.getStepZ() * 0.35 + (random.nextDouble() - 0.5) * 0.1;
        level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, x, y, z, 0, 0.015, 0);
    }
}
