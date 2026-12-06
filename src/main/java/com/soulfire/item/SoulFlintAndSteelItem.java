package com.soulfire.item;

import com.soulfire.block.SoulBrazierBlock;
import com.soulfire.registry.ModBlocks;
import com.soulfire.soul.SoulBurnHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoulFireBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Soul Flint and Steel (灵魂打火石):
 * - Ignites Soul Fire on Soul Sand/Soil and lights Soul Braziers.
 * - Right-Click directly on a mob (or Cindered Skeleton Ash Pile) to ignite Soul Burn!
 */
public class SoulFlintAndSteelItem extends Item {
    public SoulFlintAndSteelItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        Player player = context.getPlayer();

        if (state.is(ModBlocks.SOUL_BRAZIER.get()) && !state.getValue(SoulBrazierBlock.LIT)) {
            if (!level.isClientSide) {
                level.setBlock(pos, state.setValue(SoulBrazierBlock.LIT, true), 3);
                level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, 1.25F);
                if (player != null && !player.getAbilities().instabuild) {
                    context.getItemInHand().hurtAndBreak(1, player, LivingEntity.getSlotForHand(context.getHand()));
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        BlockPos firePos = pos.relative(context.getClickedFace());
        if (level.isEmptyBlock(firePos) && SoulFireBlock.canSurviveOnBlock(level.getBlockState(firePos.below()))) {
            if (!level.isClientSide) {
                level.setBlock(firePos, Blocks.SOUL_FIRE.defaultBlockState(), 11);
                level.playSound(null, firePos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, 1.3F);
                if (player != null && !player.getAbilities().instabuild) {
                    context.getItemInHand().hurtAndBreak(1, player, LivingEntity.getSlotForHand(context.getHand()));
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!player.level().isClientSide) {
            SoulBurnHelper.applySoulBurn(target, 100, false);
            player.level().playSound(null, target.blockPosition(), SoundEvents.FLINTANDSTEEL_USE, SoundSource.PLAYERS, 1.0F, 1.35F);
            if (!player.getAbilities().instabuild) {
                stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
            }
        }
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }
}
