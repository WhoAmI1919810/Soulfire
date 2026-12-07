package com.soulfire.soul;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Tracks Soul Fire block positions specifically ignited by Soul Flint and Steel (灵魂打火石)
 * on Soul Sand / Soul Soil, so standing in those flames inflicts the Soul Burn status effect!
 */
public class SoulLitFireSavedData extends SavedData {
    private static final String DATA_NAME = "soulfire_soul_lit_fires";
    private final LongOpenHashSet positions = new LongOpenHashSet();

    public static SoulLitFireSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new Factory<>(SoulLitFireSavedData::new, SoulLitFireSavedData::load),
                DATA_NAME
        );
    }

    public void markSoulLit(BlockPos pos) {
        if (positions.add(pos.asLong())) {
            setDirty();
        }
    }

    public void unmark(BlockPos pos) {
        if (positions.remove(pos.asLong())) {
            setDirty();
        }
    }

    public boolean isSoulLit(ServerLevel level, BlockPos pos) {
        long key = pos.asLong();
        if (!positions.contains(key)) return false;
        if (!level.getBlockState(pos).is(Blocks.SOUL_FIRE)) {
            positions.remove(key);
            setDirty();
            return false;
        }
        return true;
    }

    public void pruneIfNotSoulFire(ServerLevel level, BlockPos pos) {
        long key = pos.asLong();
        if (positions.contains(key) && !level.getBlockState(pos).is(Blocks.SOUL_FIRE)) {
            positions.remove(key);
            setDirty();
        }
    }

    public static SoulLitFireSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        SoulLitFireSavedData data = new SoulLitFireSavedData();
        long[] arr = tag.getLongArray("Positions");
        for (long l : arr) {
            data.positions.add(l);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLongArray("Positions", positions.toLongArray());
        return tag;
    }
}
