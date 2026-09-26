package com.lion.raidaftermath.tick;

import com.lion.raidaftermath.config.RaidAftermathConfig;
import com.lion.raidaftermath.recording.DropSuppression;
import com.lion.raidaftermath.state.RaidAftermathState;
import net.minecraft.server.world.ServerWorld;

import java.util.Map;
import java.util.WeakHashMap;

/// Loaders call this once per world tick; a frozen or off-interval tick is skipped.
public final class RaidAftermathTicker {
    private static final long TICK_INTERVAL = 10L;
    private static final Map<ServerWorld, Long> lastTickTime = new WeakHashMap<>();

    private RaidAftermathTicker() {}

    public static void onWorldTick(ServerWorld world) {
        // Every explosion and ravager tick ends its own scope before this fires; this is only a safety net.
        DropSuppression.clear();
        long time = world.getTime();
        Long last = lastTickTime.put(world, time);
        if (last != null && last == time) return;
        if (time % TICK_INTERVAL != 0L) return;

        RaidAftermathState state = RaidAftermathState.get(world);
        if (state.hasOpenRecords()) state.tick(world, RaidAftermathConfig.get());
    }
}
