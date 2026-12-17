package com.soulfire.client;

import com.soulfire.SoulfireMod;
import com.soulfire.item.SanctumMapItem;
import com.soulfire.item.SoulLanternItem;
import com.soulfire.item.SoulStaffItem;
import com.soulfire.network.StaffFireballPayload;
import com.soulfire.registry.ModEntities;
import com.soulfire.registry.ModItems;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = SoulfireMod.MOD_ID, value = Dist.CLIENT)
public final class SoulfireClient {
    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ItemProperties.register(
                    ModItems.SOUL_LANTERN_ITEM.get(),
                    ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "deployed"),
                    (stack, level, entity, seed) -> SoulLanternItem.isDeployed(stack) ? 1.0F : 0.0F
            );
            ItemProperties.register(
                    ModItems.CREATIVE_SOUL_LANTERN.get(),
                    ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "deployed"),
                    (stack, level, entity, seed) -> SoulLanternItem.isDeployed(stack) ? 1.0F : 0.0F
            );
            ItemProperties.register(
                    ModItems.SANCTUM_CHART.get(),
                    ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "attuned"),
                    (stack, level, entity, seed) -> SanctumMapItem.isAttuned(stack) ? 1.0F : 0.0F
            );
        });
    }

    @SubscribeEvent
    public static void onRegisterLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(SoulSovereignModel.LAYER_LOCATION, SoulSovereignModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.SOUL_BLAZE.get(), SoulBlazeRenderer::new);
        event.registerEntityRenderer(ModEntities.CINDERED_SKELETON.get(), CinderedSkeletonRenderer::new);
        event.registerEntityRenderer(ModEntities.SOUL_EMBER.get(), SoulEmberRenderer::new);
        event.registerEntityRenderer(ModEntities.SOUL_FIREBALL.get(), ctx -> new ThrownItemRenderer<>(ctx, 1.25F, true));
        event.registerEntityRenderer(ModEntities.SOUL_FLARE.get(), ctx -> new ThrownItemRenderer<>(ctx, 1.15F, true));
        event.registerEntityRenderer(ModEntities.EYE_OF_SOUL.get(), ctx -> new ThrownItemRenderer<>(ctx, 1.1F, true));
        event.registerEntityRenderer(ModEntities.SOUL_LANTERN.get(), SoulLanternEntityRenderer::new);
        event.registerEntityRenderer(ModEntities.SOUL_SOVEREIGN.get(), SoulSovereignRenderer::new);
        event.registerEntityRenderer(ModEntities.DARK_SOUL_CORE.get(), DarkSoulCoreRenderer::new);
        event.registerEntityRenderer(ModEntities.SOVEREIGN_LANTERN.get(), SovereignLanternRenderer::new);
    }

    @SubscribeEvent
    public static void onLeftClickEmpty(PlayerInteractEvent.LeftClickEmpty event) {
        Player player = event.getEntity();
        if (player.isSpectator()) return;
        if (player.getMainHandItem().is(ModItems.SOUL_STAFF.get())
                && SoulStaffItem.hasReadyOffhandLantern(player)
                && !player.getCooldowns().isOnCooldown(ModItems.SOUL_STAFF.get())) {
            PacketDistributor.sendToServer(StaffFireballPayload.INSTANCE);
        }
    }

    private SoulfireClient() {}
}
