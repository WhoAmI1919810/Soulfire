package com.soulfire.block;

import com.mojang.serialization.MapCodec;
import com.soulfire.registry.ModBlocks;
import com.soulfire.registry.ModItems;
import com.soulfire.soul.SoulLitFireSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoulFireBlock;
import net.minecraft.world.level.block.WaterloggedTransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Soul Grate (灵魂格栅): forged dark-iron openwork architectural grate.
 * - Seamlessly connects across all 6 directions so adjacent grates merge into a continuous 2px iron lattice
 *   framed by a solid perimeter rim.
 * - Conducts cold Soul Fire heat and glow up to 3 blocks through connected non-waterlogged grates (heat 3 -> 2 -> 1),
 *   emitting dynamic light (10 / 7 / 4), scaled rising embers, and comparator signal (15 / 10 / 5).
 * - Right-clicking with Flint & Steel or Soul Flint & Steel ignites valid Soul Fire bases, Soul Braziers,
 *   or Soul Campfires directly underneath the entire connected horizontal trench (up to 16 grates) in one strike.
 */
public class SoulGrateBlock extends WaterloggedTransparentBlock {
    public static final MapCodec<SoulGrateBlock> CODEC = simpleCodec(SoulGrateBlock::new);

    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;
    public static final BooleanProperty UP = BlockStateProperties.UP;
    public static final BooleanProperty DOWN = BlockStateProperties.DOWN;

    public static final int MAX_HEAT = 3;
    public static final IntegerProperty HEAT = IntegerProperty.create("heat", 0, MAX_HEAT);

    private static final int MAX_TRENCH_IGNITE_GRATES = 16;
    private static final int MAX_TRENCH_RADIUS = 12;

    private static final Map<Direction, BooleanProperty> PROPERTY_BY_DIRECTION = Map.of(
            Direction.NORTH, NORTH,
            Direction.EAST, EAST,
            Direction.SOUTH, SOUTH,
            Direction.WEST, WEST,
            Direction.UP, UP,
            Direction.DOWN, DOWN
    );

    private static final Direction[] HORIZONTAL_DIRS = {
            Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST
    };

    public SoulGrateBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(WATERLOGGED, false)
                .setValue(NORTH, false)
                .setValue(EAST, false)
                .setValue(SOUTH, false)
                .setValue(WEST, false)
                .setValue(UP, false)
                .setValue(DOWN, false)
                .setValue(HEAT, 0));
    }

    @Override
    protected MapCodec<? extends WaterloggedTransparentBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(NORTH, EAST, SOUTH, WEST, UP, DOWN, HEAT);
    }

    public static boolean isDirectSoulHeatSource(BlockState below) {
        return below.is(Blocks.SOUL_FIRE)
                || (below.is(Blocks.SOUL_CAMPFIRE) && below.getValue(CampfireBlock.LIT))
                || below.is(Blocks.SOUL_LANTERN)
                || below.is(Blocks.SOUL_TORCH)
                || below.is(Blocks.SOUL_WALL_TORCH)
                || below.is(ModBlocks.SOULFIRE_LAMP.get())
                || (below.is(ModBlocks.SOUL_BRAZIER.get()) && below.getValue(SoulBrazierBlock.LIT));
    }

    private int computeHeat(BlockGetter level, BlockPos pos, BlockState state) {
        if (state.getValue(WATERLOGGED)) {
            return 0;
        }
        if (isDirectSoulHeatSource(level.getBlockState(pos.below()))) {
            return MAX_HEAT;
        }
        int best = 0;
        for (Direction dir : Direction.values()) {
            BlockState neighbor = level.getBlockState(pos.relative(dir));
            if (neighbor.is(this) && !neighbor.getValue(WATERLOGGED)) {
                int conducted = neighbor.getValue(HEAT) - 1;
                if (conducted > best) {
                    best = conducted;
                }
            }
        }
        return best;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (state == null) {
            return null;
        }
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        for (Direction dir : Direction.values()) {
            state = state.setValue(PROPERTY_BY_DIRECTION.get(dir), level.getBlockState(pos.relative(dir)).is(this));
        }
        return state.setValue(HEAT, computeHeat(level, pos, state));
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level instanceof ServerLevel sl) {
            boolean waterChanged = oldState.is(this) && oldState.getValue(WATERLOGGED) != state.getValue(WATERLOGGED);
            if (!oldState.is(this) || waterChanged) {
                sl.scheduleTick(pos, this, 1);
            }
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                     LevelAccessor level, BlockPos currentPos, BlockPos neighborPos) {
        BlockState updated = super.updateShape(state, direction, neighborState, level, currentPos, neighborPos);
        BooleanProperty prop = PROPERTY_BY_DIRECTION.get(direction);
        boolean wasConnected = updated.getValue(prop);
        boolean nowConnected = neighborState.is(this);
        updated = updated.setValue(prop, nowConnected);

        if (!level.isClientSide()) {
            if (direction == Direction.DOWN || nowConnected || wasConnected || updated.getValue(HEAT) > 0) {
                level.scheduleTick(currentPos, this, 1);
            }
        }
        return updated;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int newHeat = computeHeat(level, pos, state);
        if (newHeat != state.getValue(HEAT)) {
            level.setBlock(pos, state.setValue(HEAT, newHeat), Block.UPDATE_ALL);
            level.updateNeighbourForOutputSignal(pos, this);
        }
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return state.getValue(HEAT) * 5;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return switch (rotation) {
            case CLOCKWISE_180 -> state
                    .setValue(NORTH, state.getValue(SOUTH))
                    .setValue(EAST, state.getValue(WEST))
                    .setValue(SOUTH, state.getValue(NORTH))
                    .setValue(WEST, state.getValue(EAST));
            case COUNTERCLOCKWISE_90 -> state
                    .setValue(NORTH, state.getValue(EAST))
                    .setValue(EAST, state.getValue(SOUTH))
                    .setValue(SOUTH, state.getValue(WEST))
                    .setValue(WEST, state.getValue(NORTH));
            case CLOCKWISE_90 -> state
                    .setValue(NORTH, state.getValue(WEST))
                    .setValue(EAST, state.getValue(NORTH))
                    .setValue(SOUTH, state.getValue(EAST))
                    .setValue(WEST, state.getValue(SOUTH));
            default -> state;
        };
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return switch (mirror) {
            case LEFT_RIGHT -> state
                    .setValue(NORTH, state.getValue(SOUTH))
                    .setValue(SOUTH, state.getValue(NORTH));
            case FRONT_BACK -> state
                    .setValue(EAST, state.getValue(WEST))
                    .setValue(WEST, state.getValue(EAST));
            default -> state;
        };
    }

    private boolean canIgniteBelow(Level level, BlockPos gratePos) {
        BlockPos belowPos = gratePos.below();
        BlockState below = level.getBlockState(belowPos);
        if (level.isEmptyBlock(belowPos)) {
            return SoulFireBlock.canSurviveOnBlock(level.getBlockState(belowPos.below()));
        }
        if (below.is(ModBlocks.SOUL_BRAZIER.get()) && !below.getValue(SoulBrazierBlock.LIT)) {
            return true;
        }
        return below.is(Blocks.SOUL_CAMPFIRE)
                && !below.getValue(CampfireBlock.LIT)
                && !below.getValue(CampfireBlock.WATERLOGGED);
    }

    private List<BlockPos> collectIgnitableTrench(Level level, BlockPos origin) {
        List<BlockPos> targets = new ArrayList<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        queue.add(origin);
        visited.add(origin);

        while (!queue.isEmpty() && visited.size() <= MAX_TRENCH_IGNITE_GRATES) {
            BlockPos cur = queue.poll();
            if (canIgniteBelow(level, cur)) {
                targets.add(cur);
            }
            for (Direction dir : HORIZONTAL_DIRS) {
                if (visited.size() >= MAX_TRENCH_IGNITE_GRATES) {
                    break;
                }
                BlockPos next = cur.relative(dir);
                if (visited.contains(next)) {
                    continue;
                }
                if (Math.abs(next.getX() - origin.getX()) + Math.abs(next.getZ() - origin.getZ()) > MAX_TRENCH_RADIUS) {
                    continue;
                }
                BlockState nextState = level.getBlockState(next);
                if (nextState.is(this) && !nextState.getValue(WATERLOGGED)) {
                    visited.add(next);
                    queue.add(next);
                }
            }
        }
        return targets;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        boolean isSoulFlint = stack.is(ModItems.SOUL_FLINT_AND_STEEL.get());
        boolean isFlint = isSoulFlint || stack.is(Items.FLINT_AND_STEEL);
        if (!isFlint || state.getValue(WATERLOGGED)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        List<BlockPos> targets = collectIgnitableTrench(level, pos);
        if (targets.isEmpty()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        if (level instanceof ServerLevel sl) {
            int litCount = 0;
            for (BlockPos gratePos : targets) {
                BlockPos belowPos = gratePos.below();
                BlockState below = sl.getBlockState(belowPos);
                boolean ignited = false;

                if (sl.isEmptyBlock(belowPos)) {
                    BlockState baseState = sl.getBlockState(belowPos.below());
                    if (SoulFireBlock.canSurviveOnBlock(baseState)) {
                        sl.setBlock(belowPos, Blocks.SOUL_FIRE.defaultBlockState(), Block.UPDATE_ALL_IMMEDIATE);
                        if (isSoulFlint && baseState.is(BlockTags.SOUL_FIRE_BASE_BLOCKS)) {
                            SoulLitFireSavedData.get(sl).markSoulLit(belowPos);
                        }
                        ignited = true;
                    }
                } else if (below.is(ModBlocks.SOUL_BRAZIER.get()) && !below.getValue(SoulBrazierBlock.LIT)) {
                    sl.setBlock(belowPos, below.setValue(SoulBrazierBlock.LIT, true), Block.UPDATE_ALL);
                    ignited = true;
                } else if (below.is(Blocks.SOUL_CAMPFIRE)
                        && !below.getValue(CampfireBlock.LIT)
                        && !below.getValue(CampfireBlock.WATERLOGGED)) {
                    sl.setBlock(belowPos, below.setValue(CampfireBlock.LIT, true), Block.UPDATE_ALL);
                    ignited = true;
                }

                if (ignited) {
                    litCount++;
                    sl.scheduleTick(gratePos, this, 1);
                    sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                            gratePos.getX() + 0.5, gratePos.getY() + 0.95, gratePos.getZ() + 0.5,
                            4, 0.25, 0.08, 0.25, 0.02);
                    if (isSoulFlint) {
                        sl.sendParticles(ParticleTypes.SOUL,
                                gratePos.getX() + 0.5, gratePos.getY() + 1.05, gratePos.getZ() + 0.5,
                                2, 0.2, 0.1, 0.2, 0.03);
                    }
                }
            }

            if (litCount > 0) {
                sl.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, isSoulFlint ? 1.3F : 1.1F);
                if (litCount > 1) {
                    sl.playSound(null, pos, SoundEvents.SOUL_ESCAPE.value(), SoundSource.BLOCKS, 0.85F, 1.15F);
                }
                if (!player.getAbilities().instabuild) {
                    stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
                }
            }
        }

        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(WATERLOGGED)) return;
        int heat = state.getValue(HEAT);
        if (heat <= 0) return;

        int flameChance = heat == 3 ? 3 : (heat == 2 ? 6 : 12);
        if (random.nextInt(flameChance) == 0) {
            level.addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                    pos.getX() + 0.2 + random.nextDouble() * 0.6,
                    pos.getY() + 0.92,
                    pos.getZ() + 0.2 + random.nextDouble() * 0.6,
                    0.0, 0.014 + heat * 0.002, 0.0);
        }
        if (heat >= 2 && random.nextInt(heat == 3 ? 7 : 16) == 0) {
            level.addParticle(ParticleTypes.SOUL,
                    pos.getX() + 0.25 + random.nextDouble() * 0.5,
                    pos.getY() + 1.02,
                    pos.getZ() + 0.25 + random.nextDouble() * 0.5,
                    0.0, 0.028, 0.0);
        }
    }
}
