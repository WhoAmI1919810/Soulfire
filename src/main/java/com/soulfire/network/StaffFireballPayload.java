package com.soulfire.network;

import com.soulfire.SoulfireMod;
import com.soulfire.item.SoulStaffItem;
import com.soulfire.registry.ModItems;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client-to-server request sent when a player left-clicks empty air while holding a {@link SoulStaffItem}.
 */
public record StaffFireballPayload() implements CustomPacketPayload {
    public static final StaffFireballPayload INSTANCE = new StaffFireballPayload();

    public static final Type<StaffFireballPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "staff_fireball"));

    public static final StreamCodec<ByteBuf, StaffFireballPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleOnServer(StaffFireballPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && player.isAlive() && !player.isSpectator()) {
                ItemStack mainHand = player.getMainHandItem();
                if (mainHand.is(ModItems.SOUL_STAFF.get())) {
                    SoulStaffItem.tryFireballLeftClick(player.serverLevel(), player, mainHand);
                }
            }
        });
    }
}
