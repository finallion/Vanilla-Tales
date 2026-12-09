package com.lion.occupiedvillages.village;

import com.lion.occupiedvillages.config.OccupiedVillagesConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public final class PlayerDeathEvents {
    private PlayerDeathEvents() {}

    public static void onDeath(ServerPlayer player) {
        ServerLevel world = player.level();
        VillageState.get(world).healGarrisonNear(world, player.blockPosition(), OccupiedVillagesConfig.get().activationRange);
    }
}
