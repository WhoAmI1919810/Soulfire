package com.soulfire;

import com.soulfire.entity.CinderedSkeletonEntity;
import com.soulfire.entity.DarkSoulCoreEntity;
import com.soulfire.entity.SoulBlazeEntity;
import com.soulfire.entity.SoulFireballEntity;
import com.soulfire.entity.SoulLanternEntity;
import com.soulfire.entity.SoulSovereignEntity;
import com.soulfire.entity.SovereignLanternEntity;
import com.soulfire.registry.ModAttachments;
import com.soulfire.registry.ModBlockEntities;
import com.soulfire.registry.ModBlocks;
import com.soulfire.registry.ModCreativeTabs;
import com.soulfire.registry.ModDataComponents;
import com.soulfire.registry.ModEntities;
import com.soulfire.registry.ModItems;
import com.soulfire.registry.ModMobEffects;
import com.soulfire.registry.ModPotions;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(SoulfireMod.MOD_ID)
public class SoulfireMod {
    public static final String MOD_ID = "soulfire";
    public static final Logger LOGGER = LoggerFactory.getLogger(SoulfireMod.class);

    public SoulfireMod(IEventBus modEventBus) {
        ModBlocks.BLOCKS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModEntities.ENTITY_TYPES.register(modEventBus);
        ModAttachments.ATTACHMENT_TYPES.register(modEventBus);
        ModDataComponents.DATA_COMPONENTS.register(modEventBus);
        ModMobEffects.MOB_EFFECTS.register(modEventBus);
        ModPotions.POTIONS.register(modEventBus);
        ModCreativeTabs.CREATIVE_TABS.register(modEventBus);

        modEventBus.addListener(this::onCommonSetup);
        modEventBus.addListener(this::onEntityAttributes);
        modEventBus.addListener(this::onSpawnPlacements);
        modEventBus.addListener(this::onRegisterCapabilities);
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> DispenserBlock.registerBehavior(ModItems.SOUL_FIRE_CHARGE.get(), new DefaultDispenseItemBehavior() {
            @Override
            public ItemStack execute(BlockSource source, ItemStack stack) {
                Direction dir = source.state().getValue(DispenserBlock.FACING);
                Position pos = DispenserBlock.getDispensePosition(source);
                Level level = source.level();
                SoulFireballEntity fireball = new SoulFireballEntity(level, pos.x(), pos.y(), pos.z(),
                        new Vec3(dir.getStepX(), dir.getStepY(), dir.getStepZ()));
                level.addFreshEntity(fireball);
                stack.shrink(1);
                return stack;
            }
        }));
    }

    private void onEntityAttributes(EntityAttributeCreationEvent event) {
        event.put(ModEntities.SOUL_BLAZE.get(), SoulBlazeEntity.createAttributes().build());
        event.put(ModEntities.CINDERED_SKELETON.get(), CinderedSkeletonEntity.createAttributes().build());
        event.put(ModEntities.SOUL_SOVEREIGN.get(), SoulSovereignEntity.createAttributes().build());
        event.put(ModEntities.DARK_SOUL_CORE.get(), DarkSoulCoreEntity.createAttributes().build());
        event.put(ModEntities.SOVEREIGN_LANTERN.get(), SovereignLanternEntity.createAttributes().build());
        event.put(ModEntities.SOUL_LANTERN.get(), SoulLanternEntity.createAttributes().build());
    }

    private void onSpawnPlacements(RegisterSpawnPlacementsEvent event) {
        event.register(
                ModEntities.SOUL_BLAZE.get(),
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                SoulBlazeEntity::checkSoulBlazeSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE
        );
        event.register(
                ModEntities.CINDERED_SKELETON.get(),
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                CinderedSkeletonEntity::checkCinderedSkeletonSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE
        );
    }

    private void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                ModBlockEntities.SOUL_BRAZIER.get(),
                (be, side) -> be.getExtractHandler()
        );
    }
}
