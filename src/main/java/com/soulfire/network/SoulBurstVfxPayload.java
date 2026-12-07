package com.soulfire.network;

import com.soulfire.SoulfireMod;
import com.soulfire.client.SoulBurstVfxManager;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Server -> Client VFX payload triggering 3D expanding shockwave rings, vertical soul pillars,
 * contagion soul-lightning arcs, rich particle bursts, and micro camera shake.
 */
public record SoulBurstVfxPayload(double x, double y, double z, float radius, byte style, List<Vec3> arcTargets)
        implements CustomPacketPayload {
    public static final byte STYLE_BURST = 0;
    public static final byte STYLE_SUPER_BURST = 1;
    public static final byte STYLE_FIREBALL_IMPACT = 2;
    public static final byte STYLE_SHATTER = 3;
    public static final byte STYLE_LANTERN_VOLLEY = 4;
    public static final byte STYLE_BOSS_SIGIL_WARN = 5;
    public static final byte STYLE_BOSS_SIGIL_ERUPT = 6;
    public static final byte STYLE_BOSS_STEP_PREVIEW = 7;
    public static final byte STYLE_PURPLE_NOVA = 8;
    public static final byte STYLE_BOSS_SCYTHE = 9;

    public static final Type<SoulBurstVfxPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SoulfireMod.MOD_ID, "soul_burst_vfx"));

    public static final StreamCodec<ByteBuf, SoulBurstVfxPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public SoulBurstVfxPayload decode(ByteBuf buf) {
            double x = buf.readDouble();
            double y = buf.readDouble();
            double z = buf.readDouble();
            float radius = buf.readFloat();
            byte style = buf.readByte();
            int count = Math.min(16, Math.max(0, buf.readByte() & 0xFF));
            List<Vec3> targets = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                targets.add(new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()));
            }
            return new SoulBurstVfxPayload(x, y, z, radius, style, targets);
        }

        @Override
        public void encode(ByteBuf buf, SoulBurstVfxPayload payload) {
            buf.writeDouble(payload.x);
            buf.writeDouble(payload.y);
            buf.writeDouble(payload.z);
            buf.writeFloat(payload.radius);
            buf.writeByte(payload.style);
            int count = Math.min(16, payload.arcTargets.size());
            buf.writeByte(count);
            for (int i = 0; i < count; i++) {
                Vec3 t = payload.arcTargets.get(i);
                buf.writeDouble(t.x);
                buf.writeDouble(t.y);
                buf.writeDouble(t.z);
            }
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleOnClient(SoulBurstVfxPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> SoulBurstVfxManager.spawnBurst(
                payload.x(), payload.y(), payload.z(), payload.radius(), payload.style(), payload.arcTargets()));
    }
}
