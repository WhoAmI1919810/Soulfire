package com.soulfire.block;

import com.soulfire.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class SoulSensorLanternBlockEntity extends BlockEntity {
    public enum Mode {
        ALL("all"),
        PLAYERS("players"),
        MONSTERS("monsters");

        private final String name;
        Mode(String name) { this.name = name; }
        public String getSerializedName() { return name; }
        public Mode next() { return values()[(ordinal() + 1) % values().length]; }
    }

    private Mode mode = Mode.ALL;
    private int power = 0;
    private int tickCounter = 0;

    public SoulSensorLanternBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SOUL_SENSOR_LANTERN.get(), pos, state);
    }

    public int getPower() { return power; }

    public Mode cycleMode() {
        this.mode = this.mode.next();
        setChanged();
        return this.mode;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SoulSensorLanternBlockEntity be) {
        be.tickCounter++;
        if (be.tickCounter % 5 != 0) return;

        Vec3 center = Vec3.atCenterOf(pos);
        AABB box = new AABB(pos).inflate(8.0);
        List<LivingEntity> entities = level.getEntitiesOfClass(LivingEntity.class, box, e -> {
            if (e instanceof com.soulfire.entity.SoulLanternEntity || !e.isAlive() || e.isSpectator()) return false;
            return switch (be.mode) {
                case ALL -> true;
                case PLAYERS -> e instanceof Player;
                case MONSTERS -> e instanceof Enemy;
            };
        });

        double minDistSq = Double.MAX_VALUE;
        for (LivingEntity e : entities) {
            double d = e.distanceToSqr(center);
            if (d < minDistSq) minDistSq = d;
        }

        int newPower = 0;
        if (minDistSq <= 64.0) {
            double dist = Math.sqrt(minDistSq);
            newPower = Mth.clamp(15 - (int) Math.floor((dist / 8.0) * 14.0), 1, 15);
        }

        if (newPower != be.power) {
            be.power = newPower;
            be.setChanged();
            boolean shouldLit = newPower > 0;
            if (state.getValue(SoulSensorLanternBlock.LIT) != shouldLit) {
                level.setBlock(pos, state.setValue(SoulSensorLanternBlock.LIT, shouldLit), 3);
            }
            level.updateNeighborsAt(pos, state.getBlock());
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Mode", mode.ordinal());
        tag.putInt("Power", power);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        int idx = tag.getInt("Mode");
        mode = Mode.values()[Mth.clamp(idx, 0, Mode.values().length - 1)];
        power = Mth.clamp(tag.getInt("Power"), 0, 15);
    }
}
