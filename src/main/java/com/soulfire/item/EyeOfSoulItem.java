package com.soulfire.item;

import com.soulfire.SoulfireMod;
import com.soulfire.entity.EyeOfSoulEntity;
import com.soulfire.soul.SoulAnchorSavedData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.List;

/**
 * Eye of Soul (引魂之眼):
 * - In Nether: floats toward the nearest Crying Soul Tower (泣魂塔).
 * - In Overworld: floats toward the nearest Ruined Portal (source of Crying Obsidian).
 * - Shift+Right-Click (consumes 1 Echo Shard): floats toward the player's last death point in this dimension.
 */
public class EyeOfSoulItem extends Item {
    private static final ResourceKey<Structure> CRYING_SOUL_TOWER = ResourceKey.create(
            Registries.STRUCTURE,
            ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "crying_soul_tower")
    );

    public EyeOfSoulItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel sl)) {
            return InteractionResultHolder.success(stack);
        }

        BlockPos target = null;
        String targetKey = null;
        ItemStack echoShardToConsume = ItemStack.EMPTY;

        // 1. Shift+Right-Click -> seek last death position in current dimension (requires 1 Echo Shard!)
        if (player.isShiftKeyDown()) {
            SoulAnchorSavedData data = SoulAnchorSavedData.get(sl.getServer());
            GlobalPos lastDeath = data.getLastDeath(player.getUUID());
            if (lastDeath == null || !lastDeath.dimension().equals(sl.dimension())) {
                player.displayClientMessage(Component.translatable("message.soulfire.eye_no_death")
                        .withStyle(ChatFormatting.GRAY), true);
                return InteractionResultHolder.fail(stack);
            }
            if (!player.getAbilities().instabuild) {
                echoShardToConsume = findEchoShard(player);
                if (echoShardToConsume.isEmpty()) {
                    player.displayClientMessage(Component.translatable("message.soulfire.eye_needs_echo_shard")
                            .withStyle(ChatFormatting.LIGHT_PURPLE), true);
                    return InteractionResultHolder.fail(stack);
                }
            }
            target = lastDeath.pos();
            targetKey = "message.soulfire.eye_seeking_death";
        } else if (sl.dimension().equals(Level.NETHER)) {
            // 2. Nether -> Crying Soul Tower
            var structRegistry = sl.registryAccess().registryOrThrow(Registries.STRUCTURE);
            var holderOpt = structRegistry.getHolder(CRYING_SOUL_TOWER);
            if (holderOpt.isPresent()) {
                var pair = sl.getChunkSource().getGenerator().findNearestMapStructure(
                        sl, HolderSet.direct(holderOpt.get()), player.blockPosition(), 100, false);
                if (pair != null) {
                    target = pair.getFirst();
                    targetKey = "message.soulfire.eye_seeking_tower";
                }
            }
        } else if (sl.dimension().equals(Level.OVERWORLD)) {
            // 3. Overworld -> Ruined Portal (vanilla Crying Obsidian landmark, never spoils Ancient Cities)
            target = sl.findNearestMapStructure(StructureTags.RUINED_PORTAL, player.blockPosition(), 100, false);
            if (target != null) {
                targetKey = "message.soulfire.eye_seeking_portal";
            }
        }

        if (target == null) {
            player.displayClientMessage(Component.translatable("message.soulfire.eye_none_found")
                    .withStyle(ChatFormatting.GRAY), true);
            return InteractionResultHolder.fail(stack);
        }

        EyeOfSoulEntity eye = new EyeOfSoulEntity(sl, player.getX(), player.getY(0.5), player.getZ());
        eye.signalTo(target);
        sl.addFreshEntity(eye);
        sl.playSound(null, player.blockPosition(), SoundEvents.ENDER_EYE_LAUNCH, SoundSource.PLAYERS, 0.85F, 1.35F);

        if (targetKey != null) {
            player.displayClientMessage(Component.translatable(targetKey).withStyle(ChatFormatting.AQUA), true);
        }
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
            if (!echoShardToConsume.isEmpty()) {
                echoShardToConsume.shrink(1);
            }
        }
        player.getCooldowns().addCooldown(this, 20);
        return InteractionResultHolder.consume(stack);
    }

    private static ItemStack findEchoShard(Player player) {
        if (player.getOffhandItem().is(Items.ECHO_SHARD)) {
            return player.getOffhandItem();
        }
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(Items.ECHO_SHARD)) {
                return s;
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (flag.hasShiftDown() || flag.shouldDisplayAllInformation()) {
            tooltip.add(Component.translatable("tooltip.soulfire.eye_of_soul.nether").withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.translatable("tooltip.soulfire.eye_of_soul.overworld").withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("tooltip.soulfire.eye_of_soul.shift").withStyle(ChatFormatting.LIGHT_PURPLE));
        } else {
            tooltip.add(Component.translatable("tooltip.soulfire.hold_shift",
                    Component.literal("Shift").withStyle(ChatFormatting.AQUA))
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
