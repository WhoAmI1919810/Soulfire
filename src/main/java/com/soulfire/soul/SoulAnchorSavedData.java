package com.soulfire.soul;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Authoritative cross-dimensional Overworld SavedData for SM-2 (Soul Anchor) + last death location.
 * Guarantees death-drop interception and reclamation work across ALL dimensions and unloaded chunks!
 */
public class SoulAnchorSavedData extends SavedData {
    private static final String DATA_NAME = "soulfire_soul_anchors";

    public static class AnchorVault {
        public int charges;
        public final List<ItemStack> storedItems = new ArrayList<>();
        public int storedXp;
        @Nullable
        public UUID ownerUuid;
        public boolean valid = true;

        public boolean hasStoredSoul() {
            return !storedItems.isEmpty() || storedXp > 0;
        }
    }

    private final Map<UUID, GlobalPos> playerBindings = new HashMap<>();
    private final Map<GlobalPos, AnchorVault> vaults = new HashMap<>();
    private final Map<UUID, GlobalPos> lastDeathLocations = new HashMap<>();

    public static SoulAnchorSavedData get(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        return overworld.getDataStorage().computeIfAbsent(
                new Factory<>(SoulAnchorSavedData::new, SoulAnchorSavedData::load),
                DATA_NAME
        );
    }

    public AnchorVault getOrCreateVault(GlobalPos pos) {
        AnchorVault v = vaults.computeIfAbsent(pos, k -> new AnchorVault());
        v.valid = true;
        setDirty();
        return v;
    }

    @Nullable
    public AnchorVault getVault(GlobalPos pos) {
        return vaults.get(pos);
    }

    public void bindPlayer(UUID playerUuid, GlobalPos pos) {
        AnchorVault vault = getOrCreateVault(pos);
        vault.ownerUuid = playerUuid;
        playerBindings.put(playerUuid, pos);
        setDirty();
    }

    @Nullable
    public GlobalPos getBinding(UUID playerUuid) {
        return playerBindings.get(playerUuid);
    }

    public void recordLastDeath(UUID playerUuid, GlobalPos pos) {
        lastDeathLocations.put(playerUuid, pos);
        setDirty();
    }

    @Nullable
    public GlobalPos getLastDeath(UUID playerUuid) {
        return lastDeathLocations.get(playerUuid);
    }

    public void setCharges(GlobalPos pos, int charges) {
        AnchorVault vault = getOrCreateVault(pos);
        vault.charges = Math.max(0, Math.min(4, charges));
        setDirty();
    }

    @Nullable
    public AnchorVault removeVault(GlobalPos pos) {
        AnchorVault removed = vaults.remove(pos);
        if (removed != null) {
            removed.valid = false;
            playerBindings.entrySet().removeIf(e -> e.getValue().equals(pos));
            setDirty();
        }
        return removed;
    }

    public static SoulAnchorSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        SoulAnchorSavedData data = new SoulAnchorSavedData();

        ListTag bindList = tag.getList("Bindings", Tag.TAG_COMPOUND);
        for (int i = 0; i < bindList.size(); i++) {
            CompoundTag bt = bindList.getCompound(i);
            if (bt.hasUUID("Player") && bt.contains("Dim")) {
                UUID uuid = bt.getUUID("Player");
                GlobalPos gp = readGlobalPos(bt);
                if (gp != null) data.playerBindings.put(uuid, gp);
            }
        }

        ListTag deathList = tag.getList("Deaths", Tag.TAG_COMPOUND);
        for (int i = 0; i < deathList.size(); i++) {
            CompoundTag dt = deathList.getCompound(i);
            if (dt.hasUUID("Player") && dt.contains("Dim")) {
                UUID uuid = dt.getUUID("Player");
                GlobalPos gp = readGlobalPos(dt);
                if (gp != null) data.lastDeathLocations.put(uuid, gp);
            }
        }

        ListTag vaultList = tag.getList("Vaults", Tag.TAG_COMPOUND);
        for (int i = 0; i < vaultList.size(); i++) {
            CompoundTag vt = vaultList.getCompound(i);
            GlobalPos gp = readGlobalPos(vt);
            if (gp == null) continue;
            AnchorVault vault = new AnchorVault();
            vault.charges = Math.max(0, Math.min(4, vt.getInt("Charges")));
            vault.storedXp = Math.max(0, vt.getInt("Xp"));
            vault.valid = !vt.contains("Valid") || vt.getBoolean("Valid");
            if (vt.hasUUID("Owner")) {
                vault.ownerUuid = vt.getUUID("Owner");
            }
            ListTag items = vt.getList("Items", Tag.TAG_COMPOUND);
            for (int j = 0; j < items.size(); j++) {
                ItemStack stack = ItemStack.parseOptional(registries, items.getCompound(j));
                if (!stack.isEmpty()) {
                    vault.storedItems.add(stack);
                }
            }
            data.vaults.put(gp, vault);
        }

        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag bindList = new ListTag();
        for (Map.Entry<UUID, GlobalPos> entry : playerBindings.entrySet()) {
            CompoundTag bt = new CompoundTag();
            bt.putUUID("Player", entry.getKey());
            writeGlobalPos(bt, entry.getValue());
            bindList.add(bt);
        }
        tag.put("Bindings", bindList);

        ListTag deathList = new ListTag();
        for (Map.Entry<UUID, GlobalPos> entry : lastDeathLocations.entrySet()) {
            CompoundTag dt = new CompoundTag();
            dt.putUUID("Player", entry.getKey());
            writeGlobalPos(dt, entry.getValue());
            deathList.add(dt);
        }
        tag.put("Deaths", deathList);

        ListTag vaultList = new ListTag();
        for (Map.Entry<GlobalPos, AnchorVault> entry : vaults.entrySet()) {
            CompoundTag vt = new CompoundTag();
            writeGlobalPos(vt, entry.getKey());
            AnchorVault v = entry.getValue();
            vt.putInt("Charges", v.charges);
            vt.putInt("Xp", v.storedXp);
            vt.putBoolean("Valid", v.valid);
            if (v.ownerUuid != null) {
                vt.putUUID("Owner", v.ownerUuid);
            }
            ListTag items = new ListTag();
            for (ItemStack stack : v.storedItems) {
                if (!stack.isEmpty()) {
                    items.add(stack.saveOptional(registries));
                }
            }
            vt.put("Items", items);
            vaultList.add(vt);
        }
        tag.put("Vaults", vaultList);
        return tag;
    }

    private static void writeGlobalPos(CompoundTag tag, GlobalPos gp) {
        tag.putString("Dim", gp.dimension().location().toString());
        tag.putInt("X", gp.pos().getX());
        tag.putInt("Y", gp.pos().getY());
        tag.putInt("Z", gp.pos().getZ());
    }

    @Nullable
    private static GlobalPos readGlobalPos(CompoundTag tag) {
        ResourceLocation rl = ResourceLocation.tryParse(tag.getString("Dim"));
        if (rl == null) return null;
        ResourceKey<Level> dim = ResourceKey.create(Registries.DIMENSION, rl);
        BlockPos pos = new BlockPos(tag.getInt("X"), tag.getInt("Y"), tag.getInt("Z"));
        return GlobalPos.of(dim, pos);
    }
}
