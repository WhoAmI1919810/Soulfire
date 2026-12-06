package com.soulfire.item;

import com.soulfire.entity.SoulFireballEntity;
import com.soulfire.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Soul Lantern Item (招魂提灯): portable soul capacitor (0..16 charges).
 * Automatically draws and stores nearby Soul Embers while held in either hand;
 * right-click to spend 1 charge on a Soul Fireball, or click a Soul Anchor to charge it!
 */
public class SoulLanternItem extends Item {
    public static final int MAX_CHARGES = 16;

    public SoulLanternItem(Properties properties) {
        super(properties);
    }

    public static int getCharges(ItemStack stack) {
        return Mth.clamp(stack.getOrDefault(ModDataComponents.SOUL_CHARGES.get(), 0), 0, MAX_CHARGES);
    }

    public static boolean addCharges(ItemStack stack, int delta) {
        int cur = getCharges(stack);
        int next = Mth.clamp(cur + delta, 0, MAX_CHARGES);
        if (next == cur) return false;
        stack.set(ModDataComponents.SOUL_CHARGES.get(), next);
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        int charges = getCharges(stack);
        if (charges <= 0 && !player.getAbilities().instabuild) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.soulfire.lantern_empty")
                        .withStyle(ChatFormatting.GRAY), true);
            }
            return InteractionResultHolder.fail(stack);
        }

        if (!level.isClientSide) {
            Vec3 look = player.getLookAngle();
            SoulFireballEntity fireball = new SoulFireballEntity(level, player, look);
            fireball.setPos(player.getX() + look.x * 0.8, player.getEyeY() - 0.1 + look.y * 0.8, player.getZ() + look.z * 0.8);
            level.addFreshEntity(fireball);
            level.playSound(null, player.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.0F, 1.35F);
            if (!player.getAbilities().instabuild) {
                addCharges(stack, -1);
            }
            player.getCooldowns().addCooldown(this, 10);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return getCharges(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round((float) getCharges(stack) * 13.0F / (float) MAX_CHARGES);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x49F0FF;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.soulfire.soul_lantern.charges", getCharges(stack), MAX_CHARGES)
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.soulfire.soul_lantern.hint")
                .withStyle(ChatFormatting.GRAY));
    }
}
