package com.soulfire.network;

import com.soulfire.SoulfireMod;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@EventBusSubscriber(modid = SoulfireMod.MOD_ID)
public final class ModNetwork {
    @SubscribeEvent
    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(
                SyncSoulBurnPayload.TYPE,
                SyncSoulBurnPayload.STREAM_CODEC,
                SyncSoulBurnPayload::handleOnClient
        );
        registrar.playToClient(
                SoulBurstVfxPayload.TYPE,
                SoulBurstVfxPayload.STREAM_CODEC,
                SoulBurstVfxPayload::handleOnClient
        );
        registrar.playToServer(
                StaffFireballPayload.TYPE,
                StaffFireballPayload.STREAM_CODEC,
                StaffFireballPayload::handleOnServer
        );
    }

    private ModNetwork() {}
}
