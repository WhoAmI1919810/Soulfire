package com.soulfire.soul;

import com.soulfire.SoulfireMod;
import com.soulfire.block.SoulAnchorBlock;
import com.soulfire.registry.ModBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Runtime death-interception FSM for SM-2 (Soul Anchor).
 */
@EventBusSubscriber(modid = SoulfireMod.MOD_ID)
public final class SoulAnchorEvents {
    // Transient per-death flag so LivingDropsEvent & LivingExperienceDropEvent know this death was intercepted
    private static final Map<UUID, GlobalPos> ACTIVE_INTERCEPTS = new HashMap<>();

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onPlayerDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        MinecraftServer server = player.getServer();
        if (server == null) return;

        SoulAnchorSavedData savedData = SoulAnchorSavedData.get(server);
        // Always record last death for Eye of Soul guidance!
        savedData.recordLastDeath(player.getUUID(), GlobalPos.of(player.level().dimension(), player.blockPosition()));

        // Guard: never intercept when keepInventory is ON (prevents duplication!)
        if (player.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) {
            return;
        }

        GlobalPos binding = savedData.getBinding(player.getUUID());
        if (binding == null) return;

        SoulAnchorSavedData.AnchorVault vault = savedData.getVault(binding);
        if (vault == null || !vault.valid || vault.charges < 1) return;

        // Void / Lava deaths require 2 anchor charges; standard deaths require 1 charge
        DamageSource source = event.getSource();
        boolean hazardousDeath = source.is(DamageTypes.LAVA)
                || source.is(DamageTypes.FELL_OUT_OF_WORLD)
                || player.isInLava()
                || player.getY() < player.level().getMinBuildHeight();
        int chargeCost = hazardousDeath ? 2 : 1;

        if (vault.charges < chargeCost) {
            player.sendSystemMessage(Component.translatable(
                    "message.soulfire.anchor_insufficient_charge",
                    chargeCost, vault.charges
            ).withStyle(ChatFormatting.LIGHT_PURPLE));
            return;
        }

        // If target chunk is loaded, verify block is still a SoulAnchorBlock
        ServerLevel targetLevel = server.getLevel(binding.dimension());
        if (targetLevel != null && targetLevel.isLoaded(binding.pos())) {
            BlockState state = targetLevel.getBlockState(binding.pos());
            if (!state.is(ModBlocks.SOUL_ANCHOR.get())) {
                vault.valid = false;
                savedData.setDirty();
                return;
            }
        }

        // Commit interception: consume chargeCost and preserve 50% XP
        vault.charges -= chargeCost;
        int preservedXp = (int) Math.floor(player.totalExperience * 0.50);
        vault.storedXp += Math.max(0, preservedXp);
        savedData.setDirty();

        ACTIVE_INTERCEPTS.put(player.getUUID(), binding);

        player.sendSystemMessage(Component.translatable(
                "message.soulfire.anchor_intercepted",
                binding.pos().getX(), binding.pos().getY(), binding.pos().getZ(),
                chargeCost, vault.charges
        ).withStyle(ChatFormatting.AQUA));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlayerDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        GlobalPos binding = ACTIVE_INTERCEPTS.remove(player.getUUID());
        if (binding == null) return;
        MinecraftServer server = player.getServer();
        if (server == null) return;

        SoulAnchorSavedData savedData = SoulAnchorSavedData.get(server);
        SoulAnchorSavedData.AnchorVault vault = savedData.getVault(binding);
        if (vault == null) return;

        for (ItemEntity itemEntity : event.getDrops()) {
            ItemStack stack = itemEntity.getItem();
            if (!stack.isEmpty()) {
                vault.storedItems.add(stack.copy());
            }
        }
        event.getDrops().clear();
        savedData.setDirty();

        // Immediately sync loaded anchor blockstate + arrival VFX
        ServerLevel targetLevel = server.getLevel(binding.dimension());
        if (targetLevel != null && targetLevel.isLoaded(binding.pos())) {
            BlockState state = targetLevel.getBlockState(binding.pos());
            if (state.is(ModBlocks.SOUL_ANCHOR.get())) {
                targetLevel.setBlock(binding.pos(),
                        state.setValue(SoulAnchorBlock.CHARGES, vault.charges)
                                .setValue(SoulAnchorBlock.HAS_SOUL, vault.hasStoredSoul()),
                        3);
                targetLevel.playSound(null, binding.pos(), SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, SoundSource.BLOCKS, 1.0F, 1.3F);
                targetLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                        binding.pos().getX() + 0.5, binding.pos().getY() + 1.1, binding.pos().getZ() + 0.5,
                        28, 0.35, 0.45, 0.35, 0.05);
            }
        }
    }

    @SubscribeEvent
    public static void onExperienceDrop(LivingExperienceDropEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && ACTIVE_INTERCEPTS.containsKey(player.getUUID())) {
            event.setDroppedExperience(0);
            event.setCanceled(true);
        }
    }

    private SoulAnchorEvents() {}
}
