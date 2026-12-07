package com.soulfire.soul;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Per-entity Soulfire attachment data.
 * Tracks Soul Fire ignition ticks (blue flames, distinct from the Soul Burn MobEffect),
 * Soul Burst anti-recursion cooldown, Soul Arrow flag & enchantment level, Reinforced flag, and Soul TNT flag.
 */
public class SoulBurnData {
    public static final Codec<SoulBurnData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("ticks", 0).forGetter(SoulBurnData::getSoulFireTicks),
            Codec.INT.optionalFieldOf("burst_cd", 0).forGetter(SoulBurnData::getBurstCooldown),
            Codec.BOOL.optionalFieldOf("soul_arrow", false).forGetter(SoulBurnData::isSoulArrow),
            Codec.INT.optionalFieldOf("soul_flame_lvl", 0).forGetter(SoulBurnData::getSoulFlameLevel),
            Codec.BOOL.optionalFieldOf("reinforced", false).forGetter(SoulBurnData::isReinforced),
            Codec.BOOL.optionalFieldOf("soul_tnt", false).forGetter(SoulBurnData::isSoulTnt)
    ).apply(instance, SoulBurnData::new));

    private int soulFireTicks;
    private int burstCooldown;
    private boolean soulArrow;
    private int soulFlameLevel;
    private boolean reinforced;
    private boolean soulTnt;

    private boolean hasEverSynced = false;
    private int lastSyncedSoulFireTicks = -1;
    private int lastSyncedSoulBurnLevel = 0;
    private boolean lastSyncedArrow = false;
    private boolean lastSyncedReinforced = false;
    private boolean lastSyncedSoulTnt = false;

    private long lastWardEnvBlockTick = -1000L;
    private long lastWardDeductTick = -1000L;

    public SoulBurnData() {
        this(0, 0, false, 0, false, false);
    }

    public SoulBurnData(int soulFireTicks, int burstCooldown, boolean soulArrow, int soulFlameLevel,
                        boolean reinforced, boolean soulTnt) {
        this.soulFireTicks = Math.max(0, soulFireTicks);
        this.burstCooldown = Math.max(0, burstCooldown);
        this.soulArrow = soulArrow;
        this.soulFlameLevel = Math.max(0, soulFlameLevel);
        this.reinforced = reinforced;
        this.soulTnt = soulTnt;
    }

    public int getSoulFireTicks() { return soulFireTicks; }
    public void setSoulFireTicks(int soulFireTicks) { this.soulFireTicks = Math.max(0, soulFireTicks); }

    public int getBurstCooldown() { return burstCooldown; }
    public void setBurstCooldown(int burstCooldown) { this.burstCooldown = Math.max(0, burstCooldown); }

    public boolean isSoulArrow() { return soulArrow; }
    public void setSoulArrow(boolean soulArrow) { this.soulArrow = soulArrow; }

    /** 0 = environmental Soul Fire / Cindered Skeleton arrow; 1..2 = fired with soulfire:soul_flame enchantment. */
    public int getSoulFlameLevel() { return soulFlameLevel; }
    public void setSoulFlameLevel(int soulFlameLevel) { this.soulFlameLevel = Math.max(0, soulFlameLevel); }

    public boolean isReinforced() { return reinforced; }
    public void setReinforced(boolean reinforced) { this.reinforced = reinforced; }

    public boolean isSoulTnt() { return soulTnt; }
    public void setSoulTnt(boolean soulTnt) { this.soulTnt = soulTnt; }

    public long getLastWardEnvBlockTick() { return lastWardEnvBlockTick; }
    public void setLastWardEnvBlockTick(long tick) { this.lastWardEnvBlockTick = tick; }

    public long getLastWardDeductTick() { return lastWardDeductTick; }
    public void setLastWardDeductTick(long tick) { this.lastWardDeductTick = tick; }

    public boolean needsSync(int soulBurnLevel, boolean effectiveReinforced) {
        if (!hasEverSynced) {
            return soulFireTicks > 0 || soulBurnLevel > 0 || soulArrow || soulTnt;
        }
        if (lastSyncedSoulBurnLevel != soulBurnLevel) return true;
        if (lastSyncedArrow != soulArrow) return true;
        if (lastSyncedSoulTnt != soulTnt) return true;
        if (lastSyncedReinforced != effectiveReinforced && (soulFireTicks > 0 || soulBurnLevel > 0)) return true;
        boolean wasOnSoulFire = lastSyncedSoulFireTicks > 0;
        boolean nowOnSoulFire = soulFireTicks > 0;
        if (wasOnSoulFire != nowOnSoulFire) return true;
        return nowOnSoulFire && Math.abs(lastSyncedSoulFireTicks - soulFireTicks) >= 40;
    }

    public void markSynced(int soulBurnLevel, boolean effectiveReinforced) {
        this.hasEverSynced = true;
        this.lastSyncedSoulFireTicks = this.soulFireTicks;
        this.lastSyncedSoulBurnLevel = soulBurnLevel;
        this.lastSyncedArrow = this.soulArrow;
        this.lastSyncedReinforced = effectiveReinforced;
        this.lastSyncedSoulTnt = this.soulTnt;
    }
}
