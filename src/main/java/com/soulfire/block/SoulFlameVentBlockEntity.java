package com.soulfire.block;

import com.soulfire.registry.ModBlockEntities;
import com.soulfire.registry.ModDamageTypes;
import com.soulfire.soul.SoulBurnHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.List;

public class SoulFlameVentBlockEntity extends BlockEntity {
    private int tickCounter = 0;

    public SoulFlameVentBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SOUL_FLAME_VENT.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SoulFlameVentBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        if (!state.getValue(SoulFlameVentBlock.POWERED)) return;

        be.tickCounter++;
        if (be.tickCounter % 5 != 0) return;

        Direction dir = state.getValue(SoulFlameVentBlock.FACING);
        int reach = 0;
        for (int i = 1; i <= 4; i++) {
            BlockPos check = pos.relative(dir, i);
            if (sl.getBlockState(check).isSolidRender(sl, check)) {
                break;
            }
            reach = i;
        }
        if (reach == 0) return;

        // Emit cyan flame jet particles
        for (int i = 1; i <= reach; i++) {
            double px = pos.getX() + 0.5 + dir.getStepX() * (i - 0.3);
            double py = pos.getY() + 0.5 + dir.getStepY() * (i - 0.3);
            double pz = pos.getZ() + 0.5 + dir.getStepZ() * (i - 0.3);
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, px, py, pz, 2,
                    0.12, 0.12, 0.12, 0.04);
        }

        if (be.tickCounter % 20 == 0) {
            sl.playSound(null, pos, SoundEvents.BLAZE_BURN, SoundSource.BLOCKS, 0.35F, 1.45F);
        }

        // Damage & ignite LivingEntities ONLY (never ItemEntity or blocks!)
        BlockPos endPos = pos.relative(dir, reach);
        AABB jetBox = new AABB(pos.relative(dir)).minmax(new AABB(endPos)).inflate(0.15);
        List<LivingEntity> victims = sl.getEntitiesOfClass(LivingEntity.class, jetBox,
                e -> !(e instanceof com.soulfire.entity.SoulLanternEntity) && e.isAlive());
        boolean dealDamage = (be.tickCounter % 15 == 0);
        for (LivingEntity victim : victims) {
            SoulBurnHelper.applySoulFire(victim, 60, false);
            if (dealDamage && (!SoulBurnHelper.isFireImmuneEntity(victim) || SoulBurnHelper.hasSoulBurn(victim))) {
                victim.hurt(ModDamageTypes.soulBurn(sl), 1.5F);
            }
        }
    }
}
