package com.soulfire.item;

import com.soulfire.block.SoulBrazierBlock;
import com.soulfire.registry.ModBlocks;
import com.soulfire.soul.SoulBurnHelper;
import com.soulfire.soul.SoulLitFireSavedData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoulFireBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Soul Flint and Steel (灵魂打火石):
 * - Ignites Soul Fire on Soul Sand/Soil that inflicts the Soul Burn status effect on entities standing in it!
 * - Lights Soul Braziers.
 * - Ignites TNT into non-destructive Soul TNT (applies Soul Burn to entities in blast range without breaking blocks).
 * - Right-Click directly on a mob (or Cindered Skeleton Ash Pile) to inflict Soul Burn + Soul Fire!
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

        // Ignite TNT into non-destructive Soul TNT!
        if (state.is(Blocks.TNT)) {
            if (level instanceof ServerLevel sl && SoulBurnHelper.igniteSoulTnt(sl, pos, player)) {
                if (player != null && !player.getAbilities().instabuild) {
                    context.getItemInHand().hurtAndBreak(1, player, LivingEntity.getSlotForHand(context.getHand()));
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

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
        BlockState belowState = level.getBlockState(firePos.below());
        if (level.isEmptyBlock(firePos) && SoulFireBlock.canSurviveOnBlock(belowState)) {
            if (level instanceof ServerLevel sl) {
                sl.setBlock(firePos, Blocks.SOUL_FIRE.defaultBlockState(), 11);
                if (belowState.is(BlockTags.SOUL_FIRE_BASE_BLOCKS)) {
                    SoulLitFireSavedData.get(sl).markSoulLit(firePos);
                    sl.sendParticles(ParticleTypes.SOUL,
                            firePos.getX() + 0.5, firePos.getY() + 0.35, firePos.getZ() + 0.5,
                            5, 0.2, 0.15, 0.2, 0.02);
                }
                sl.playSound(null, firePos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, 1.3F);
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
            SoulBurnHelper.applySoulBurnAndFire(target, 100, 1, false);
            player.level().playSound(null, target.blockPosition(), SoundEvents.FLINTANDSTEEL_USE, SoundSource.PLAYERS, 1.0F, 1.35F);
            if (!player.getAbilities().instabuild) {
                stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
            }
        }
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (flag.hasShiftDown() || flag.shouldDisplayAllInformation()) {
            tooltip.add(Component.translatable("tooltip.soulfire.soul_flint.fire").withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.translatable("tooltip.soulfire.soul_flint.tnt").withStyle(ChatFormatting.LIGHT_PURPLE));
        } else {
            tooltip.add(Component.translatable("tooltip.soulfire.hold_shift",
                    Component.literal("Shift").withStyle(ChatFormatting.AQUA))
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
