package com.soulfire.registry;

import com.soulfire.SoulfireMod;
import com.soulfire.block.CinderedSkullBlock;
import com.soulfire.block.CryingSoulAltarBlock;
import com.soulfire.block.SoulAnchorBlock;
import com.soulfire.block.SoulBrazierBlock;
import com.soulfire.block.SoulFlameVentBlock;
import com.soulfire.block.SoulRodBlock;
import com.soulfire.block.SoulRunedObsidianBlock;
import com.soulfire.block.SoulSensorLanternBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS =
            DeferredRegister.createBlocks(SoulfireMod.MOD_ID);

    public static final DeferredBlock<SoulAnchorBlock> SOUL_ANCHOR = BLOCKS.register(
            "soul_anchor",
            () -> new SoulAnchorBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .requiresCorrectToolForDrops()
                    .strength(35.0F, 1200.0F)
                    .sound(SoundType.STONE)
                    .noOcclusion()
                    .lightLevel(state -> {
                        if (state.getValue(SoulAnchorBlock.HAS_SOUL)) return 15;
                        int charges = state.getValue(SoulAnchorBlock.CHARGES);
                        return charges == 0 ? 3 : 5 + charges * 2;
                    }))
    );

    public static final DeferredBlock<SoulBrazierBlock> SOUL_BRAZIER = BLOCKS.register(
            "soul_brazier",
            () -> new SoulBrazierBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .requiresCorrectToolForDrops()
                    .strength(6.0F, 600.0F)
                    .sound(SoundType.BASALT)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(SoulBrazierBlock.LIT) ? 13 : 2))
    );

    public static final DeferredBlock<SoulFlameVentBlock> SOUL_FLAME_VENT = BLOCKS.register(
            "soul_flame_vent",
            () -> new SoulFlameVentBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DEEPSLATE)
                    .requiresCorrectToolForDrops()
                    .strength(4.5F, 12.0F)
                    .sound(SoundType.BASALT)
                    .lightLevel(state -> state.getValue(SoulFlameVentBlock.POWERED) ? 11 : 0))
    );

    public static final DeferredBlock<SoulSensorLanternBlock> SOUL_SENSOR_LANTERN = BLOCKS.register(
            "soul_sensor_lantern",
            () -> new SoulSensorLanternBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .requiresCorrectToolForDrops()
                    .strength(3.5F, 6.0F)
                    .sound(SoundType.LANTERN)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(SoulSensorLanternBlock.LIT) ? 14 : 5))
    );

    public static final DeferredBlock<SoulRodBlock> SOUL_ROD = BLOCKS.register(
            "soul_rod",
            () -> new SoulRodBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_CYAN)
                    .instabreak()
                    .noOcclusion()
                    .sound(SoundType.GLASS)
                    .lightLevel(state -> 14))
    );

    public static final DeferredBlock<SoulRunedObsidianBlock> SOUL_RUNED_OBSIDIAN = BLOCKS.register(
            "soul_runed_obsidian",
            () -> new SoulRunedObsidianBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .requiresCorrectToolForDrops()
                    .strength(35.0F, 1200.0F)
                    .sound(SoundType.STONE)
                    .lightLevel(state -> state.getValue(SoulRunedObsidianBlock.ACTIVATED) ? 13 : 8))
    );

    public static final DeferredBlock<CinderedSkullBlock> CINDERED_SKULL = BLOCKS.register(
            "cindered_skull",
            () -> new CinderedSkullBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(1.5F, 6.0F)
                    .sound(SoundType.BONE_BLOCK)
                    .noOcclusion()
                    .pushReaction(PushReaction.DESTROY)
                    .lightLevel(state -> 7))
    );

    public static final DeferredBlock<CryingSoulAltarBlock> CRYING_SOUL_ALTAR = BLOCKS.register(
            "crying_soul_altar",
            () -> new CryingSoulAltarBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(-1.0F, 3600000.0F)
                    .noLootTable()
                    .pushReaction(PushReaction.BLOCK)
                    .sound(SoundType.STONE)
                    .noOcclusion()
                    .lightLevel(state -> {
                        if (state.getValue(CryingSoulAltarBlock.SUMMONING)) return 15;
                        int s = state.getValue(CryingSoulAltarBlock.SKULLS);
                        return 4 + s * 3;
                    }))
    );

    private ModBlocks() {}
}
