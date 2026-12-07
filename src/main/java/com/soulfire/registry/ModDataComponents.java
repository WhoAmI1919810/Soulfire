package com.soulfire.registry;

import com.mojang.serialization.Codec;
import com.soulfire.SoulfireMod;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModDataComponents {
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, SoulfireMod.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SOUL_CHARGES =
            DATA_COMPONENTS.registerComponentType(
                    "soul_charges",
                    builder -> builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT)
            );

    /** UUID string of the currently deployed floating SoulLanternEntity linked to this item stack (present iff disabled/deployed). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> DEPLOYED_LANTERN_ID =
            DATA_COMPONENTS.registerComponentType(
                    "deployed_lantern_id",
                    builder -> builder.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8)
            );

    /**
     * Live-synced offhand Soul Lantern charge bar mirrored on a mainhand Soul Staff:
     * absent / &lt; 0 = no offhand lantern (show durability bar);
     * 0..32 = active offhand lantern charges;
     * 100..132 = deployed offhand lantern charges (100 + charges).
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> STAFF_LANTERN_BAR =
            DATA_COMPONENTS.registerComponentType(
                    "staff_lantern_bar",
                    builder -> builder.networkSynchronized(ByteBufCodecs.VAR_INT)
            );

    /** Locked Boss Arena structure target for {@code soulfire:sanctum_chart}. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GlobalPos>> SANCTUM_TARGET =
            DATA_COMPONENTS.registerComponentType(
                    "sanctum_target",
                    builder -> builder.persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC)
            );

    private ModDataComponents() {}
}
