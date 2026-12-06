package com.soulfire.network;

import com.soulfire.SoulfireMod;
import com.soulfire.client.SoulBurnClientState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SyncSoulBurnPayload(int entityId, int ticksRemaining, boolean soulArrow) implements CustomPacketPayload {
    public static final Type<SyncSoulBurnPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "sync_soul_burn"));

    public static final StreamCodec<ByteBuf, SyncSoulBurnPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SyncSoulBurnPayload::entityId,
            ByteBufCodecs.VAR_INT, SyncSoulBurnPayload::ticksRemaining,
            ByteBufCodecs.BOOL, SyncSoulBurnPayload::soulArrow,
            SyncSoulBurnPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleOnClient(SyncSoulBurnPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> SoulBurnClientState.update(payload.entityId(), payload.ticksRemaining(), payload.soulArrow()));
    }
}
