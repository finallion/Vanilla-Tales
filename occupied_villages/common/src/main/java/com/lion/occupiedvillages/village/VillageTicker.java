package com.lion.occupiedvillages.village;

import net.minecraft.server.world.ServerWorld;

import java.util.Map;
import java.util.WeakHashMap;

/// Drives the per-world tick, skipped once already run for a world's current game time.
public final class VillageTicker {
    private static final Map<ServerWorld, Long> lastTickTime = new WeakHashMap<>();

    private VillageTicker() {}

    public static void tick(ServerWorld world) {
        long time = world.getTime();
        Long previous = lastTickTime.put(world, time);
        if (previous != null && previous == time) return;
        VillageState.get(world).tick(world);
    }
}
