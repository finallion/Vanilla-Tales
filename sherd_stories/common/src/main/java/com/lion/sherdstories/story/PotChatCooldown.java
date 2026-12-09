package com.lion.sherdstories.story;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

public final class PotChatCooldown {
    private static final long COOLDOWN_TICKS = 40;
    private static final long PRUNE_AGE_TICKS = COOLDOWN_TICKS * 4;
    private static final Map<UUID, Long> lastUse = new HashMap<>();

    private PotChatCooldown() {}

    public static boolean ready(ServerPlayer player) {
        Long last = lastUse.get(player.getUUID());

        if (last == null) {
            return true;
        }

        long delta = player.level().getGameTime() - last;
        return delta < 0 || delta >= COOLDOWN_TICKS;
    }

    public static void markUsed(ServerPlayer player) {
        long now = player.level().getGameTime();
        lastUse.put(player.getUUID(), now);
        lastUse.values().removeIf(tick -> Math.abs(now - tick) > PRUNE_AGE_TICKS);
    }
}
