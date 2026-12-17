package com.soulfire.soul;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Tracks first-time vs repeat defeats of The Soul Sovereign across the world so the first
 * Boss reward chest yields maximum treasure while subsequent clears yield slightly leaner repeat loot.
 */
public class SoulSovereignSavedData extends SavedData {
    private static final String DATA_NAME = "soulfire_soul_sovereign";

    private final Set<UUID> defeatedPlayers = new HashSet<>();
    private int totalDefeats = 0;

    public static SoulSovereignSavedData get(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        return overworld.getDataStorage().computeIfAbsent(
                new Factory<>(SoulSovereignSavedData::new, SoulSovereignSavedData::load),
                DATA_NAME
        );
    }

    /** Returns {@code true} if defeating the Boss right now would count as a first-time defeat. */
    public boolean isFirstDefeat(@Nullable UUID killerUuid) {
        if (killerUuid != null) {
            return !defeatedPlayers.contains(killerUuid);
        }
        return totalDefeats == 0;
    }

    /** Records a completed Soul Sovereign defeat after rewards have been safely delivered. */
    public void recordDefeat(@Nullable UUID killerUuid) {
        if (killerUuid != null) {
            defeatedPlayers.add(killerUuid);
        }
        totalDefeats++;
        setDirty();
    }

    /**
     * Records a Soul Sovereign defeat and returns {@code true} if this counts as a first-time defeat
     * (either the killer player has never defeated the Boss before, or for non-player kills, the first world kill).
     */
    public boolean recordDefeatAndCheckFirst(@Nullable UUID killerUuid) {
        boolean isFirst = isFirstDefeat(killerUuid);
        recordDefeat(killerUuid);
        return isFirst;
    }

    public int getTotalDefeats() {
        return totalDefeats;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("TotalDefeats", totalDefeats);
        ListTag list = new ListTag();
        for (UUID id : defeatedPlayers) {
            list.add(StringTag.valueOf(id.toString()));
        }
        tag.put("DefeatedPlayers", list);
        return tag;
    }

    public static SoulSovereignSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        SoulSovereignSavedData data = new SoulSovereignSavedData();
        data.totalDefeats = tag.getInt("TotalDefeats");
        ListTag list = tag.getList("DefeatedPlayers", Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            try {
                data.defeatedPlayers.add(UUID.fromString(list.getString(i)));
            } catch (IllegalArgumentException ignored) {
            }
        }
        return data;
    }
}
