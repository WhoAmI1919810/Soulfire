package com.soulfire.item;

import com.soulfire.SoulfireMod;
import com.soulfire.network.SoulBurstVfxPayload;
import com.soulfire.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * Sanctum Chart (泣魂圣坛秘图): Nether-calibrated locator chart for {@code soulfire:soul_sovereign_arena}.
 * Avoids vanilla Nether map compass spin by locking the arena's exact coordinates, pulsing a luminous
 * cyan-violet guiding ribbon toward the Sanctum on right-click (reusable, never consumed), and gently
 * drifting directional embers while held in the Nether.
 */
public class SanctumMapItem extends Item {
    public static final ResourceKey<Structure> SOUL_SOVEREIGN_ARENA = ResourceKey.create(
            Registries.STRUCTURE,
            ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "soul_sovereign_arena")
    );

    public SanctumMapItem(Properties properties) {
        super(properties);
    }

    public static boolean isAttuned(ItemStack stack) {
        return stack.has(ModDataComponents.SANCTUM_TARGET.get());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel sl)) {
            return InteractionResultHolder.success(stack);
        }
        if (!sl.dimension().equals(Level.NETHER)) {
            sl.playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.45F, 1.35F);
            return InteractionResultHolder.fail(stack);
        }

        GlobalPos stored = stack.get(ModDataComponents.SANCTUM_TARGET.get());
        BlockPos target = (stored != null && stored.dimension().equals(Level.NETHER) && !player.isShiftKeyDown())
                ? stored.pos()
                : null;

        if (target == null) {
            var structRegistry = sl.registryAccess().registryOrThrow(Registries.STRUCTURE);
            var holderOpt = structRegistry.getHolder(SOUL_SOVEREIGN_ARENA);
            if (holderOpt.isPresent()) {
                var pair = sl.getChunkSource().getGenerator().findNearestMapStructure(
                        sl, HolderSet.direct(holderOpt.get()), player.blockPosition(), 160, false);
                if (pair != null) {
                    target = pair.getFirst();
                    stack.set(ModDataComponents.SANCTUM_TARGET.get(), GlobalPos.of(Level.NETHER, target));
                }
            }
        }

        if (target == null) {
            sl.playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.5F, 1.15F);
            return InteractionResultHolder.fail(stack);
        }

        Vec3 start = player.getEyePosition().add(0.0, -0.15, 0.0);
        double dx = (target.getX() + 0.5) - start.x;
        double dz = (target.getZ() + 0.5) - start.z;
        double horizDist = Math.hypot(dx, dz);

        Vec3 guideEnd;
        if (horizDist <= 14.0) {
            guideEnd = new Vec3(target.getX() + 0.5, player.getY() + 1.5, target.getZ() + 0.5);
        } else {
            double nx = dx / horizDist;
            double nz = dz / horizDist;
            guideEnd = start.add(nx * 14.0, 2.2, nz * 14.0);
        }

        // Vivid directional Soul Fire + crying-obsidian guiding trail (reusable, no item drop)
        for (int i = 1; i <= 22; i++) {
            double u = i / 22.0;
            Vec3 p = start.lerp(guideEnd, u);
            sl.sendParticles(
                    i % 3 == 0 ? ParticleTypes.REVERSE_PORTAL : ParticleTypes.SOUL_FIRE_FLAME,
                    p.x, p.y, p.z, 1, 0.06, 0.06, 0.06, 0.01
            );
        }
        sl.sendParticles(ParticleTypes.SOUL, guideEnd.x, guideEnd.y, guideEnd.z, 6, 0.25, 0.25, 0.25, 0.02);

        PacketDistributor.sendToPlayersNear(sl, null, start.x, start.y, start.z, 48.0,
                new SoulBurstVfxPayload(start.x, start.y, start.z, 1.2F,
                        SoulBurstVfxPayload.STYLE_LANTERN_VOLLEY, List.of(guideEnd)));

        sl.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9F, 1.35F);
        sl.playSound(null, player.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 0.8F, 1.2F);
        player.getCooldowns().addCooldown(this, 30);
        return InteractionResultHolder.sidedSuccess(stack, false);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        if (level.isClientSide || !(level instanceof ServerLevel sl) || !(entity instanceof Player player)) return;
        if (!sl.dimension().equals(Level.NETHER) || player.tickCount % 25 != 0) return;

        boolean held = isSelected || player.getOffhandItem() == stack;
        if (!held) return;

        GlobalPos stored = stack.get(ModDataComponents.SANCTUM_TARGET.get());
        if (stored == null || !stored.dimension().equals(Level.NETHER)) return;

        BlockPos target = stored.pos();
        double dx = (target.getX() + 0.5) - player.getX();
        double dz = (target.getZ() + 0.5) - player.getZ();
        double dist = Math.hypot(dx, dz);
        if (dist < 10.0) return;

        double nx = dx / dist;
        double nz = dz / dist;
        Vec3 origin = player.getEyePosition().add(nx * 1.4, -0.25, nz * 1.4);
        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, origin.x, origin.y, origin.z, 0, nx * 0.14, 0.03, nz * 0.14, 1.0);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return isAttuned(stack) || super.isFoil(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        GlobalPos stored = stack.get(ModDataComponents.SANCTUM_TARGET.get());
        if (stored != null) {
            BlockPos pos = stored.pos();
            tooltip.add(Component.translatable("tooltip.soulfire.sanctum_chart.coords", pos.getX(), pos.getZ())
                    .withStyle(ChatFormatting.AQUA));
        }
        if (flag.hasShiftDown() || flag.shouldDisplayAllInformation()) {
            tooltip.add(Component.translatable("tooltip.soulfire.sanctum_chart.shift")
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        } else {
            tooltip.add(Component.translatable("tooltip.soulfire.hold_shift",
                    Component.literal("Shift").withStyle(ChatFormatting.AQUA))
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
