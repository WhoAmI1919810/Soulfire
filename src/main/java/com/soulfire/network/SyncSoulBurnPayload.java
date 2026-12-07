package com.soulfire.network;

import com.soulfire.SoulfireMod;
import com.soulfire.client.SoulBurnClientState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Synchronizes Soul Fire ignition (blue flames), Soul Burn status effect level (orbiting blue particles),
 * Soul Arrow state, Reinforced state, and Soul TNT state to tracking clients.
 */
public record SyncSoulBurnPayload(
        int entityId,
        int soulFireTicks,
        int soulBurnLevel,
        boolean soulArrow,
        boolean reinforced,
        boolean soulTnt
) implements CustomPacketPayload {
    public static final Type<SyncSoulBurnPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "sync_soul_burn"));

    public static final StreamCodec<ByteBuf, SyncSoulBurnPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SyncSoulBurnPayload::entityId,
            ByteBufCodecs.VAR_INT, SyncSoulBurnPayload::soulFireTicks,
            ByteBufCodecs.VAR_INT, SyncSoulBurnPayload::soulBurnLevel,
            ByteBufCodecs.BOOL, SyncSoulBurnPayload::soulArrow,
            ByteBufCodecs.BOOL, SyncSoulBurnPayload::reinforced,
            ByteBufCodecs.BOOL, SyncSoulBurnPayload::soulTnt,
            SyncSoulBurnPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleOnClient(SyncSoulBurnPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> SoulBurnClientState.update(
                payload.entityId(),
                payload.soulFireTicks(),
                payload.soulBurnLevel(),
                payload.soulArrow(),
                payload.reinforced(),
                payload.soulTnt()
        ));
    }
}
