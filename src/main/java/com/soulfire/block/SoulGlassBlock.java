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
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Soul Glass (幽魂玻璃): smoky cyan ethereal glass smelted from Soul Sand.
 * - Players may walk straight through walls, jump up through ceilings, stand safely on floors,
 *   and hold Shift to drop down through floors.
 * - Solid barrier against all non-player entities (monsters, animals, projectiles, dropped items).
 * - Cannot be placed directly inside a living non-player mob, and clears its selection outline
 *   while a player's eyes are inside the block so walking through never mis-targets the glass.
 */
public class SoulGlassBlock extends TransparentBlock {
    public SoulGlassBlock(Properties properties) {
        super(properties);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        // Prevent exploiting Player's empty collision shape to trap non-player mobs inside solid glass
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
            if (isEyeInside(player, pos)) {
                return Shapes.empty();
            }
        }
        return super.getShape(state, level, pos, context);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (context instanceof EntityCollisionContext ecc && ecc.getEntity() instanceof Player) {
            if (context.isAbove(Shapes.block(), pos, true) && !context.isDescending()) {
                return Shapes.block();
            }
            return Shapes.empty();
        }
        return super.getCollisionShape(state, level, pos, context);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (level.isClientSide && entity instanceof Player
                && entity.getDeltaMovement().lengthSqr() > 1.0e-4
                && level.random.nextInt(12) == 0) {
            level.addParticle(ParticleTypes.SOUL,
                    pos.getX() + 0.15 + level.random.nextDouble() * 0.7,
                    pos.getY() + 0.2 + level.random.nextDouble() * 0.6,
                    pos.getZ() + 0.15 + level.random.nextDouble() * 0.7,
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

    static boolean isEyeInside(Player player, BlockPos pos) {
        Vec3 eye = player.getEyePosition();
        return eye.x >= pos.getX() && eye.x <= pos.getX() + 1.0
                && eye.y >= pos.getY() && eye.y <= pos.getY() + 1.0
                && eye.z >= pos.getZ() && eye.z <= pos.getZ() + 1.0;
    }
}
