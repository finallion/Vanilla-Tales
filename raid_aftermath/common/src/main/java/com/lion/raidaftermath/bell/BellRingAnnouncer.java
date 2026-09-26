package com.lion.raidaftermath.bell;

import com.lion.raidaftermath.state.RaidAftermathState;
import com.lion.raidaftermath.village.VillageLookup;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/// Announces a village's damaged houses on a player's bell ring, throttled per player.
public final class BellRingAnnouncer {
    private static final long COOLDOWN_TICKS = 10L;
    private static final Map<UUID, Long> lastRing = new HashMap<>();

    private BellRingAnnouncer() {}

    public static void onPlayerRing(ServerWorld world, ServerPlayerEntity player, BlockPos bellPos) {
        long now = world.getTime();
        Long last = lastRing.get(player.getUuid());
        if (last != null && now >= last && now - last < COOLDOWN_TICKS) return;
        lastRing.put(player.getUuid(), now);

        VillageLookup.findStart(world, bellPos).ifPresent(start -> {
            int houses = RaidAftermathState.get(world).houseCountFor(VillageLookup.villageKey(start));
            if (houses == 0) return;
            Text message = houses == 1
                    ? Text.translatableWithFallback("raid_aftermath.bell.houses_damaged_singular", "1 house damaged")
                    : Text.translatableWithFallback("raid_aftermath.bell.houses_damaged_plural", "%s houses damaged", houses);
            player.sendMessage(message, true);
        });
    }
}
