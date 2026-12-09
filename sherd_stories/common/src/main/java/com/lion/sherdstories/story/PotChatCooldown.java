package com.lion.sherdstories.story;

import net.minecraft.server.network.ServerPlayerEntity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class PotChatCooldown {
    private static final long COOLDOWN_TICKS = 40;
    private static final long PRUNE_AGE_TICKS = COOLDOWN_TICKS * 4;
    private static final Map<UUID, Long> lastUse = new HashMap<>();

    private PotChatCooldown() {}

    public static boolean ready(ServerPlayerEntity player) {
        Long last = lastUse.get(player.getUuid());

        if (last == null) {
            return true;
        }

        long delta = player.getEntityWorld().getTime() - last;
        return delta < 0 || delta >= COOLDOWN_TICKS;
    }

    public static void markUsed(ServerPlayerEntity player) {
        long now = player.getEntityWorld().getTime();
        lastUse.put(player.getUuid(), now);
        lastUse.values().removeIf(tick -> Math.abs(now - tick) > PRUNE_AGE_TICKS);
    }
}
