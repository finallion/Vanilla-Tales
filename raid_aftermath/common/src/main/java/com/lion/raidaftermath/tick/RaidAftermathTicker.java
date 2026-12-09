package com.lion.raidaftermath.tick;

import com.lion.raidaftermath.config.RaidAftermathConfig;
import com.lion.raidaftermath.state.RaidAftermathState;
import net.minecraft.server.level.ServerLevel;

import java.util.Map;
import java.util.WeakHashMap;

/// Loaders call this once per world tick; a frozen tick is skipped.
/// Workers are held on their spots every tick, jobs advance only every TICK_INTERVAL ticks.
public final class RaidAftermathTicker {
    private static final long TICK_INTERVAL = 10L;
    private static final Map<ServerLevel, Long> lastTickTime = new WeakHashMap<>();

    private RaidAftermathTicker() {}

    public static void onWorldTick(ServerLevel world) {
        long time = world.getGameTime();
        Long last = lastTickTime.put(world, time);

        if (last != null && last == time) {
            return;
        }

        RaidAftermathState state = RaidAftermathState.get(world);
        state.holdWorkers(world);

        if (time % TICK_INTERVAL != 0L) {
            return;
        }

        if (state.hasOpenRecords()) {
            state.tick(world, RaidAftermathConfig.get());
        }
    }
}
