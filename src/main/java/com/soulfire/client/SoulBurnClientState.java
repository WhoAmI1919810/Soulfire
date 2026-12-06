package com.soulfire.client;

import com.soulfire.SoulfireMod;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-side synced Soul Burn state cache (driven by SyncSoulBurnPayload).
 */
@EventBusSubscriber(modid = SoulfireMod.MOD_ID, value = Dist.CLIENT)
public final class SoulBurnClientState {
    private static final Map<Integer, Integer> BURN_TICKS = new ConcurrentHashMap<>();
    private static final Map<Integer, Boolean> SOUL_ARROWS = new ConcurrentHashMap<>();

    public static void update(int entityId, int ticksRemaining, boolean soulArrow) {
        if (ticksRemaining > 0) {
            BURN_TICKS.put(entityId, ticksRemaining);
        } else {
            BURN_TICKS.remove(entityId);
        }
        if (soulArrow) {
            SOUL_ARROWS.put(entityId, true);
        } else {
            SOUL_ARROWS.remove(entityId);
        }
    }

    public static boolean isSoulBurning(Entity entity) {
        return BURN_TICKS.getOrDefault(entity.getId(), 0) > 0;
    }

    public static boolean isSoulArrow(Entity entity) {
        return SOUL_ARROWS.getOrDefault(entity.getId(), false);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Iterator<Map.Entry<Integer, Integer>> it = BURN_TICKS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, Integer> entry = it.next();
            int next = entry.getValue() - 1;
            if (next <= 0) {
                it.remove();
            } else {
                entry.setValue(next);
            }
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        BURN_TICKS.clear();
        SOUL_ARROWS.clear();
    }

    private SoulBurnClientState() {}
}
