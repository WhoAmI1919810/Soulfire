package com.soulfire.registry;

import com.soulfire.SoulfireMod;
import com.soulfire.block.CryingSoulAltarBlockEntity;
import com.soulfire.block.SoulAnchorBlockEntity;
import com.soulfire.block.SoulBrazierBlockEntity;
import com.soulfire.block.SoulFlameVentBlockEntity;
import com.soulfire.block.SoulSensorLanternBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SoulfireMod.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SoulAnchorBlockEntity>> SOUL_ANCHOR =
            BLOCK_ENTITIES.register("soul_anchor", () ->
                    BlockEntityType.Builder.of(SoulAnchorBlockEntity::new, ModBlocks.SOUL_ANCHOR.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SoulBrazierBlockEntity>> SOUL_BRAZIER =
            BLOCK_ENTITIES.register("soul_brazier", () ->
                    BlockEntityType.Builder.of(SoulBrazierBlockEntity::new, ModBlocks.SOUL_BRAZIER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SoulFlameVentBlockEntity>> SOUL_FLAME_VENT =
            BLOCK_ENTITIES.register("soul_flame_vent", () ->
                    BlockEntityType.Builder.of(SoulFlameVentBlockEntity::new, ModBlocks.SOUL_FLAME_VENT.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SoulSensorLanternBlockEntity>> SOUL_SENSOR_LANTERN =
            BLOCK_ENTITIES.register("soul_sensor_lantern", () ->
                    BlockEntityType.Builder.of(SoulSensorLanternBlockEntity::new, ModBlocks.SOUL_SENSOR_LANTERN.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CryingSoulAltarBlockEntity>> CRYING_SOUL_ALTAR =
            BLOCK_ENTITIES.register("crying_soul_altar", () ->
                    BlockEntityType.Builder.of(CryingSoulAltarBlockEntity::new, ModBlocks.CRYING_SOUL_ALTAR.get()).build(null));

    private ModBlockEntities() {}
}
