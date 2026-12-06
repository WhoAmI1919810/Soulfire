package com.soulfire.soul;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public class SoulBurnData {
    public static final Codec<SoulBurnData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("ticks", 0).forGetter(SoulBurnData::getTicksRemaining),
            Codec.INT.optionalFieldOf("burst_cd", 0).forGetter(SoulBurnData::getBurstCooldown),
            Codec.BOOL.optionalFieldOf("soul_arrow", false).forGetter(SoulBurnData::isSoulArrow),
            Codec.BOOL.optionalFieldOf("reinforced", false).forGetter(SoulBurnData::isReinforced)
    ).apply(instance, SoulBurnData::new));

    private int ticksRemaining;
    private int burstCooldown;
    private boolean soulArrow;
    private boolean reinforced;
    private int lastSyncedTicks = -1;
    private boolean lastSyncedArrow = false;

    public SoulBurnData() {
        this(0, 0, false, false);
    }

    public SoulBurnData(int ticksRemaining, int burstCooldown, boolean soulArrow, boolean reinforced) {
        this.ticksRemaining = Math.max(0, ticksRemaining);
        this.burstCooldown = Math.max(0, burstCooldown);
        this.soulArrow = soulArrow;
        this.reinforced = reinforced;
    }

    public int getTicksRemaining() { return ticksRemaining; }
    public void setTicksRemaining(int ticksRemaining) { this.ticksRemaining = Math.max(0, ticksRemaining); }

    public int getBurstCooldown() { return burstCooldown; }
    public void setBurstCooldown(int burstCooldown) { this.burstCooldown = Math.max(0, burstCooldown); }

    public boolean isSoulArrow() { return soulArrow; }
    public void setSoulArrow(boolean soulArrow) { this.soulArrow = soulArrow; }

    public boolean isReinforced() { return reinforced; }
    public void setReinforced(boolean reinforced) { this.reinforced = reinforced; }

    public boolean needsSync() {
        if (lastSyncedArrow != soulArrow) return true;
        if (lastSyncedTicks < 0) return ticksRemaining > 0 || soulArrow;
        boolean wasBurning = lastSyncedTicks > 0;
        boolean nowBurning = ticksRemaining > 0;
        if (wasBurning != nowBurning) return true;
        return nowBurning && Math.abs(lastSyncedTicks - ticksRemaining) >= 40;
    }

    public void markSynced() {
        this.lastSyncedTicks = this.ticksRemaining;
        this.lastSyncedArrow = this.soulArrow;
    }
}
