package com.soulfire.client;

import com.soulfire.SoulfireMod;
import com.soulfire.registry.ModEntities;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = SoulfireMod.MOD_ID, value = Dist.CLIENT)
public final class SoulfireClient {
    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.SOUL_BLAZE.get(), SoulBlazeRenderer::new);
        event.registerEntityRenderer(ModEntities.CINDERED_SKELETON.get(), CinderedSkeletonRenderer::new);
        event.registerEntityRenderer(ModEntities.SOUL_EMBER.get(), SoulEmberRenderer::new);
        event.registerEntityRenderer(ModEntities.SOUL_FIREBALL.get(), ctx -> new ThrownItemRenderer<>(ctx, 1.25F, true));
        event.registerEntityRenderer(ModEntities.SOUL_FLARE.get(), ctx -> new ThrownItemRenderer<>(ctx, 1.15F, true));
        event.registerEntityRenderer(ModEntities.EYE_OF_SOUL.get(), ctx -> new ThrownItemRenderer<>(ctx, 1.1F, true));
    }

    private SoulfireClient() {}
}
