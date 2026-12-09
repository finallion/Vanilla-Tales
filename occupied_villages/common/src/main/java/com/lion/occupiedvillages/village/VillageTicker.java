package com.lion.occupiedvillages.village;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;

public final class VillageTicker {
    private static final Map<ServerLevel, Long> lastTickTime = new WeakHashMap<>();

    private VillageTicker() {}

    public static void tick(ServerLevel world) {
        long time = world.getGameTime();
        Long previous = lastTickTime.put(world, time);

        if (previous != null && previous == time) {
            return;
        }

        VillageState.get(world).tick(world);
    }
}
