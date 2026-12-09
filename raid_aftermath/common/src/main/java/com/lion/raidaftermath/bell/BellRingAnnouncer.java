package com.lion.raidaftermath.bell;

import com.lion.raidaftermath.state.RaidAftermathState;
import com.lion.raidaftermath.village.VillageLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public final class BellRingAnnouncer {
    private BellRingAnnouncer() {}

    public static void onPlayerRing(ServerLevel world, ServerPlayer player, BlockPos bellPos) {
        VillageLookup.findStart(world, bellPos).ifPresent(start -> {
            int houses = RaidAftermathState.get(world).houseCountFor(VillageLookup.villageKey(start));

            if (houses == 0) {
                return;
            }

            Component message = houses == 1
                    ? Component.translatableWithFallback("raid_aftermath.bell.houses_damaged_singular", "1 house damaged")
                    : Component.translatableWithFallback("raid_aftermath.bell.houses_damaged_plural", "%s houses damaged", houses);
            player.sendOverlayMessage(message);
        });
    }
}
