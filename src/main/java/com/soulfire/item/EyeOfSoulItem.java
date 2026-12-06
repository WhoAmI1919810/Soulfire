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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Eye of Soul (引魂之眼):
 * - Shift+Right-Click: floats toward the player's last death point (if in same dimension).
 * - In Nether: floats toward the nearest Crying Soul Tower (泣魂塔).
 * - In Overworld: floats toward the nearest Ancient City.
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

        // 1. Shift+Right-Click -> seek last death position in current dimension
        if (player.isShiftKeyDown()) {
            SoulAnchorSavedData data = SoulAnchorSavedData.get(sl.getServer());
            GlobalPos lastDeath = data.getLastDeath(player.getUUID());
            if (lastDeath != null && lastDeath.dimension().equals(sl.dimension())) {
                target = lastDeath.pos();
                targetKey = "message.soulfire.eye_seeking_death";
            } else {
                player.displayClientMessage(Component.translatable("message.soulfire.eye_no_death")
                        .withStyle(ChatFormatting.GRAY), true);
                return InteractionResultHolder.fail(stack);
            }
        } else {
            // 2. Nether -> Crying Soul Tower; Overworld -> Ancient City
            ResourceKey<Structure> structKey = sl.dimension().equals(Level.NETHER)
                    ? CRYING_SOUL_TOWER
                    : BuiltinStructures.ANCIENT_CITY;
            var structRegistry = sl.registryAccess().registryOrThrow(Registries.STRUCTURE);
            var holderOpt = structRegistry.getHolder(structKey);
            if (holderOpt.isPresent()) {
                var pair = sl.getChunkSource().getGenerator().findNearestMapStructure(
                        sl, HolderSet.direct(holderOpt.get()), player.blockPosition(), 100, false);
                if (pair != null) {
                    target = pair.getFirst();
                    targetKey = sl.dimension().equals(Level.NETHER)
                            ? "message.soulfire.eye_seeking_tower"
                            : "message.soulfire.eye_seeking_city";
                }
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
        }
        player.getCooldowns().addCooldown(this, 20);
        return InteractionResultHolder.consume(stack);
    }
}
