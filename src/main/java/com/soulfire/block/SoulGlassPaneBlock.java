package com.soulfire.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Soul Glass Pane (幽魂玻璃板): thin ethereal glass curtain wall.
 * - Players may walk right through panes (or stand on the top rim unless holding Shift).
 * - Solid barrier against all non-player entities (monsters, animals, projectiles, dropped items).
 * - Prevents placing directly inside non-player mobs and clears outline while player eyes are inside the pane cell.
 */
public class SoulGlassPaneBlock extends IronBarsBlock {
    public SoulGlassPaneBlock(Properties properties) {
        super(properties);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        boolean blockedByMob = !level.getEntitiesOfClass(LivingEntity.class, new AABB(pos),
                e -> !(e instanceof Player) && e.isAlive() && !e.isSpectator()).isEmpty();
        if (blockedByMob) {
            return null;
        }
        return super.getStateForPlacement(context);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (context instanceof EntityCollisionContext ecc && ecc.getEntity() instanceof Player player) {
            if (SoulGlassBlock.isEyeInside(player, pos)) {
                return Shapes.empty();
            }
        }
        return super.getShape(state, level, pos, context);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (context instanceof EntityCollisionContext ecc && ecc.getEntity() instanceof Player) {
            VoxelShape shape = super.getCollisionShape(state, level, pos, context);
            if (!shape.isEmpty() && context.isAbove(shape, pos, true) && !context.isDescending()) {
                return shape;
            }
            return Shapes.empty();
        }
        return super.getCollisionShape(state, level, pos, context);
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (level.isClientSide && entity instanceof Player
                && entity.getDeltaMovement().lengthSqr() > 1.0e-4
                && level.random.nextInt(12) == 0) {
            level.addParticle(ParticleTypes.SOUL,
                    pos.getX() + 0.2 + level.random.nextDouble() * 0.6,
                    pos.getY() + 0.25 + level.random.nextDouble() * 0.5,
                    pos.getZ() + 0.2 + level.random.nextDouble() * 0.6,
                    0.0, 0.02, 0.0);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (flag.hasShiftDown() || flag.shouldDisplayAllInformation()) {
            tooltip.add(Component.translatable("tooltip.soulfire.soul_glass.shift")
                    .withStyle(ChatFormatting.AQUA));
        } else {
            tooltip.add(Component.translatable("tooltip.soulfire.hold_shift",
                    Component.literal("Shift").withStyle(ChatFormatting.AQUA))
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
