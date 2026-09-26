package com.lion.occupiedvillages.village;

import com.lion.occupiedvillages.config.OccupiedVillagesConfig;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

public final class PlayerDeathEvents {
    private PlayerDeathEvents() {}

    public static void onDeath(ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        VillageState.get(world).healGarrisonNear(world, player.getBlockPos(), OccupiedVillagesConfig.get().activationRange);
    }
}
