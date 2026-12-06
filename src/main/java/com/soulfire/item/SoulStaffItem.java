package com.soulfire.item;

import com.soulfire.entity.SoulEmberEntity;
import com.soulfire.entity.SoulFireballEntity;
import com.soulfire.soul.SoulBurnHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Soul Staff (招魂权杖):
 * - Right-Click: fires a non-destructive Soul Fireball (triggers Soul Burst on Soul Burning targets).
 * - Shift+Right-Click: triggers Soul Burst (魂焰迸裂) on all Soul Burning mobs within 14m
 *   and vacuums nearby Soul Embers toward the caster!
 */
public class SoulStaffItem extends Item {
    public SoulStaffItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel sl)) {
            return InteractionResultHolder.success(stack);
        }

        if (player.isShiftKeyDown()) {
            // Detonate Soul Burst on all Soul Burning entities within 14m + vacuum embers!
            AABB box = player.getBoundingBox().inflate(14.0);
            List<LivingEntity> burningTargets = sl.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e != player && e.isAlive() && !e.isAlliedTo(player) && SoulBurnHelper.isSoulBurning(e));
            int bursts = 0;
            for (LivingEntity target : burningTargets) {
                if (SoulBurnHelper.triggerSoulBurst(target, player, player)) {
                    bursts++;
                }
            }

            // Pull nearby Soul Embers toward player
            List<SoulEmberEntity> embers = sl.getEntitiesOfClass(SoulEmberEntity.class, box);
            for (SoulEmberEntity ember : embers) {
                Vec3 pull = player.getEyePosition().subtract(ember.position()).normalize().scale(0.45);
                ember.setDeltaMovement(pull);
            }

            if (bursts > 0 || !embers.isEmpty()) {
                sl.playSound(null, player.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.1F, 1.15F);
                sl.sendParticles(ParticleTypes.SOUL, player.getX(), player.getY() + 1.0, player.getZ(),
                        16, 0.5, 0.5, 0.5, 0.06);
                if (!player.getAbilities().instabuild) {
                    stack.hurtAndBreak(Math.max(1, bursts), player, LivingEntity.getSlotForHand(hand));
                }
                player.getCooldowns().addCooldown(this, 24);
                return InteractionResultHolder.consume(stack);
            } else {
                player.displayClientMessage(Component.translatable("message.soulfire.staff_no_targets")
                        .withStyle(ChatFormatting.GRAY), true);
                return InteractionResultHolder.pass(stack);
            }
        }

        // Standard Right-Click: launch Soul Fireball
        Vec3 look = player.getLookAngle();
        SoulFireballEntity fireball = new SoulFireballEntity(sl, player, look);
        fireball.setPos(player.getX() + look.x * 0.9, player.getEyeY() - 0.1 + look.y * 0.9, player.getZ() + look.z * 0.9);
        sl.addFreshEntity(fireball);
        sl.playSound(null, player.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.85F, 1.35F);

        if (!player.getAbilities().instabuild) {
            stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
        }
        player.getCooldowns().addCooldown(this, 14);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.soulfire.soul_staff.use").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.soulfire.soul_staff.shift").withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
