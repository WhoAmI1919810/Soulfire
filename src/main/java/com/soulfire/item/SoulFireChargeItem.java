package com.soulfire.item;

import com.soulfire.block.SoulBrazierBlock;
import com.soulfire.entity.SoulFireballEntity;
import com.soulfire.registry.ModBlocks;
import com.soulfire.soul.SoulBurnHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoulFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Soul Fire Charge (灵魂火焰弹): right-click in air to hurl a non-destructive Soul Fireball
 * that applies Soul Burn and detonates Soul Burst; right-click on Soul Sand/Soil to ignite Soul Fire.
 */
public class SoulFireChargeItem extends Item {
    public SoulFireChargeItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);

        if (state.is(Blocks.TNT)) {
            if (level instanceof ServerLevel sl && SoulBurnHelper.igniteSoulTnt(sl, pos, context.getPlayer())) {
                if (context.getPlayer() == null || !context.getPlayer().getAbilities().instabuild) {
                    context.getItemInHand().shrink(1);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (state.is(ModBlocks.SOUL_BRAZIER.get()) && !state.getValue(SoulBrazierBlock.LIT)) {
            if (!level.isClientSide) {
                level.setBlock(pos, state.setValue(SoulBrazierBlock.LIT, true), 3);
                level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 1.0F, 1.2F);
                if (context.getPlayer() == null || !context.getPlayer().getAbilities().instabuild) {
                    context.getItemInHand().shrink(1);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        BlockPos firePos = pos.relative(context.getClickedFace());
        if (level.isEmptyBlock(firePos) && SoulFireBlock.canSurviveOnBlock(level.getBlockState(firePos.below()))) {
            if (!level.isClientSide) {
                level.setBlock(firePos, Blocks.SOUL_FIRE.defaultBlockState(), 11);
                level.playSound(null, firePos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 1.0F, 1.25F);
                if (context.getPlayer() == null || !context.getPlayer().getAbilities().instabuild) {
                    context.getItemInHand().shrink(1);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        return InteractionResult.PASS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            Vec3 look = player.getLookAngle();
            SoulFireballEntity fireball = new SoulFireballEntity(level, player, look);
            fireball.setPos(player.getX() + look.x * 0.8, player.getEyeY() - 0.1 + look.y * 0.8, player.getZ() + look.z * 0.8);
            level.addFreshEntity(fireball);
            level.playSound(null, player.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.9F, 1.3F);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            player.getCooldowns().addCooldown(this, 10);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
