package com.soulfire.block;

import com.soulfire.registry.ModBlockEntities;
import com.soulfire.soul.SoulAnchorSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Reconciles SoulAnchorBlock state with Overworld SoulAnchorSavedData upon chunk load
 * and tracks absorbed Soul Embers (every 3 embers = +1 anchor charge).
 */
public class SoulAnchorBlockEntity extends BlockEntity {
    private int absorbedEmbers = 0;
    private int syncTicker = 0;

    public SoulAnchorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SOUL_ANCHOR.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SoulAnchorBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        be.syncTicker++;
        if (be.syncTicker == 1 || be.syncTicker % 40 == 0) {
            be.reconcileWithSavedData(sl, pos, state);
        }
    }

    public void reconcileWithSavedData(ServerLevel sl, BlockPos pos, BlockState state) {
        SoulAnchorSavedData data = SoulAnchorSavedData.get(sl.getServer());
        GlobalPos gp = GlobalPos.of(sl.dimension(), pos);
        SoulAnchorSavedData.AnchorVault vault = data.getVault(gp);
        if (vault == null) {
            if (state.getValue(SoulAnchorBlock.CHARGES) > 0) {
                vault = data.getOrCreateVault(gp);
                vault.charges = state.getValue(SoulAnchorBlock.CHARGES);
                data.setDirty();
            }
            return;
        }
        int targetCharges = Math.max(0, Math.min(4, vault.charges));
        boolean targetHasSoul = vault.hasStoredSoul();
        if (state.getValue(SoulAnchorBlock.CHARGES) != targetCharges
                || state.getValue(SoulAnchorBlock.HAS_SOUL) != targetHasSoul) {
            sl.setBlock(pos, state
                    .setValue(SoulAnchorBlock.CHARGES, targetCharges)
                    .setValue(SoulAnchorBlock.HAS_SOUL, targetHasSoul), 3);
        }
    }

    public boolean absorbSoulEmber() {
        if (!(level instanceof ServerLevel sl)) return false;
        BlockState state = getBlockState();
        if (state.getValue(SoulAnchorBlock.CHARGES) >= 4) return false;
        absorbedEmbers++;
        if (absorbedEmbers >= SoulAnchorBlock.LANTERN_CHARGE_COST) {
            absorbedEmbers = 0;
            SoulAnchorBlock.addCharge(sl, worldPosition, state, 1);
        }
        setChanged();
        return true;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("AbsorbedEmbers", absorbedEmbers);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        absorbedEmbers = tag.getInt("AbsorbedEmbers");
    }
}
