package com.soulfire.item;

import com.soulfire.entity.SoulFlareEntity;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Soul Flare Rocket (灵魂烟花侦察弹): launches skyward, detonating in a brilliant cyan ring
 * that illuminates and applies Glowing (12s) to hostile mobs in a 32-block radius below.
 */
public class SoulFlareRocketItem extends Item {
    public SoulFlareRocketItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            SoulFlareEntity flare = new SoulFlareEntity(level, player);
            flare.setPos(player.getX(), player.getEyeY(), player.getZ());
            level.addFreshEntity(flare);
            level.playSound(null, player.blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.0F, 1.25F);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            player.getCooldowns().addCooldown(this, 20);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
