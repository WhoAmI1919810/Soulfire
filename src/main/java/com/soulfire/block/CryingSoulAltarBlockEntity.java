package com.soulfire.block;

import com.soulfire.entity.SoulSovereignEntity;
import com.soulfire.network.SoulBurstVfxPayload;
import com.soulfire.registry.ModBlockEntities;
import com.soulfire.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * Drives the 3-second (60 tick) Boss awakening ritual on {@link CryingSoulAltarBlock}.
 */
public class CryingSoulAltarBlockEntity extends BlockEntity {
    public static final int RITUAL_DURATION = 60;
    private int ritualTicks = 0;

    public CryingSoulAltarBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CRYING_SOUL_ALTAR.get(), pos, state);
    }

    public void beginRitual() {
        this.ritualTicks = 1;
        setChanged();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CryingSoulAltarBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        if (!state.getValue(CryingSoulAltarBlock.SUMMONING)) {
            if (be.ritualTicks > 0) {
                be.ritualTicks = 0;
                be.setChanged();
            }
            return;
        }

        if (sl.getDifficulty() == Difficulty.PEACEFUL) {
            be.ritualTicks = 0;
            sl.setBlock(pos, state.setValue(CryingSoulAltarBlock.SKULLS, 0).setValue(CryingSoulAltarBlock.SUMMONING, false), Block.UPDATE_ALL);
            be.setChanged();
            return;
        }

        be.ritualTicks++;
        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + 0.9;
        double cz = pos.getZ() + 0.5;

        // Rising cyan-violet spiral ritual particles
        double angle = be.ritualTicks * 0.42;
        double radius = Math.max(0.25, 2.2 * (1.0 - be.ritualTicks / (double) RITUAL_DURATION));
        for (int arm = 0; arm < 2; arm++) {
            double a = angle + arm * Math.PI;
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    cx + Math.cos(a) * radius, cy + be.ritualTicks * 0.045, cz + Math.sin(a) * radius,
                    2, 0.08, 0.08, 0.08, 0.02);
            sl.sendParticles(ParticleTypes.REVERSE_PORTAL,
                    cx + Math.cos(a + 0.8) * radius, cy + 0.2, cz + Math.sin(a + 0.8) * radius,
                    1, 0.06, 0.12, 0.06, 0.04);
        }

        if (be.ritualTicks == 1 || be.ritualTicks == 20 || be.ritualTicks == 40) {
            float pitch = 0.72F + (be.ritualTicks / (float) RITUAL_DURATION) * 0.55F;
            sl.playSound(null, pos, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 1.35F, pitch);
            sl.playSound(null, pos, SoundEvents.SOUL_ESCAPE.value(), SoundSource.BLOCKS, 1.4F, pitch + 0.1F);
        }

        if (be.ritualTicks >= RITUAL_DURATION) {
            be.ritualTicks = 0;
            sl.setBlock(pos, state.setValue(CryingSoulAltarBlock.SKULLS, 0).setValue(CryingSoulAltarBlock.SUMMONING, false), Block.UPDATE_ALL);
            be.setChanged();

            SoulSovereignEntity boss = ModEntities.SOUL_SOVEREIGN.get().create(sl);
            if (boss != null) {
                boss.moveTo(cx, pos.getY() + 1.25, cz, sl.random.nextFloat() * 360.0F, 0.0F);
                boss.setArenaCenter(pos);
                boss.setPersistenceRequired();
                sl.addFreshEntity(boss);

                sl.playSound(null, cx, cy + 1.0, cz, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.25F, 0.85F);
                sl.playSound(null, cx, cy + 1.0, cz, SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE, 1.8F, 0.75F);
                PacketDistributor.sendToPlayersNear(sl, null, cx, cy + 1.0, cz, 64.0,
                        new SoulBurstVfxPayload(cx, cy + 1.0, cz, 7.5F, SoulBurstVfxPayload.STYLE_SUPER_BURST, List.of()));
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("RitualTicks", ritualTicks);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ritualTicks = tag.getInt("RitualTicks");
    }
}
