package com.soulfire.soul;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public class ItemInfusionData {
    public static final Codec<ItemInfusionData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("progress", 0).forGetter(ItemInfusionData::getProgressTicks),
            Codec.INT.optionalFieldOf("grace", 0).forGetter(ItemInfusionData::getGraceTicks)
    ).apply(instance, ItemInfusionData::new));

    private int progressTicks;
    private int graceTicks;

    public ItemInfusionData() {
        this(0, 0);
    }

    public ItemInfusionData(int progressTicks, int graceTicks) {
        this.progressTicks = Math.max(0, progressTicks);
        this.graceTicks = Math.max(0, graceTicks);
    }

    public int getProgressTicks() { return progressTicks; }
    public void setProgressTicks(int progressTicks) { this.progressTicks = Math.max(0, progressTicks); }

    public int getGraceTicks() { return graceTicks; }
    public void setGraceTicks(int graceTicks) { this.graceTicks = Math.max(0, graceTicks); }
}
