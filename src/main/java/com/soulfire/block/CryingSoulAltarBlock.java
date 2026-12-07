package com.soulfire.block;

import com.mojang.serialization.MapCodec;
import com.soulfire.entity.SoulSovereignEntity;
import com.soulfire.registry.ModBlockEntities;
import com.soulfire.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Unbreakable, immovable Crying Soul Altar (泣魂祭坛) anchored at the center of the Soul Sovereign Arena.
 * Accepts 3 Cindered Skulls (0..3); on the 3rd skull, triggers a 3-second (60t) Soulfire awakening ritual
 * that summons The Soul Sovereign and resets to 0/3 for repeatable challenges.
 */
public class CryingSoulAltarBlock extends BaseEntityBlock {
    public static final MapCodec<CryingSoulAltarBlock> CODEC = simpleCodec(CryingSoulAltarBlock::new);
    public static final IntegerProperty SKULLS = IntegerProperty.create("skulls", 0, 3);
    public static final BooleanProperty SUMMONING = BooleanProperty.create("summoning");

    private static final VoxelShape SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 12.0, 16.0);

    public CryingSoulAltarBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(SKULLS, 0)
                .setValue(SUMMONING, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SKULLS, SUMMONING);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CryingSoulAltarBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ModBlockEntities.CRYING_SOUL_ALTAR.get(),
                CryingSoulAltarBlockEntity::serverTick);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(ModItems.CINDERED_SKULL.get())) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        int current = state.getValue(SKULLS);
        boolean summoning = state.getValue(SUMMONING);
        if (summoning || current >= 3) {
            return ItemInteractionResult.CONSUME;
        }

        if (level instanceof ServerLevel sl) {
            // Prevent stacking a second Boss while one is already active in this arena
            List<SoulSovereignEntity> activeBosses = sl.getEntitiesOfClass(
                    SoulSovereignEntity.class,
                    new AABB(pos).inflate(48.0),
                    SoulSovereignEntity::isAlive
            );
            if (!activeBosses.isEmpty()) {
                sl.playSound(null, pos, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 0.7F, 0.7F);
                return ItemInteractionResult.CONSUME;
            }

            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            int next = current + 1;
            boolean startSummon = next >= 3;
            level.setBlock(pos, state.setValue(SKULLS, next).setValue(SUMMONING, startSummon), Block.UPDATE_ALL);

            sl.playSound(null, pos, SoundEvents.END_PORTAL_FRAME_FILL, SoundSource.BLOCKS, 1.0F, 0.85F + next * 0.15F);
            sl.playSound(null, pos, SoundEvents.SOUL_ESCAPE.value(), SoundSource.BLOCKS, 0.9F, 1.15F);
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + 0.5, pos.getY() + 0.95, pos.getZ() + 0.5,
                    14, 0.35, 0.2, 0.35, 0.04);

            if (startSummon && level.getBlockEntity(pos) instanceof CryingSoulAltarBlockEntity be) {
                be.beginRitual();
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        int skulls = state.getValue(SKULLS);
        boolean summoning = state.getValue(SUMMONING);
        if (summoning) {
            for (int i = 0; i < 3; i++) {
                double ang = random.nextDouble() * Math.PI * 2.0;
                double r = 0.35 + random.nextDouble() * 0.45;
                level.addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                        pos.getX() + 0.5 + Math.cos(ang) * r,
                        pos.getY() + 0.85 + random.nextDouble() * 0.6,
                        pos.getZ() + 0.5 + Math.sin(ang) * r,
                        0.0, 0.08, 0.0);
            }
            if (random.nextInt(2) == 0) {
                level.addParticle(ParticleTypes.REVERSE_PORTAL,
                        pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.9,
                        pos.getY() + 1.1,
                        pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.9,
                        0.0, 0.05, 0.0);
            }
        } else if (skulls > 0 && random.nextInt(4 - skulls) == 0) {
            level.addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                    pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.6,
                    pos.getY() + 0.85,
                    pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.6,
                    0.0, 0.025, 0.0);
        } else if (random.nextInt(6) == 0) {
            level.addParticle(ParticleTypes.FALLING_OBSIDIAN_TEAR,
                    pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.7,
                    pos.getY() + 0.45,
                    pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.7,
                    0.0, 0.0, 0.0);
        }
    }
}
