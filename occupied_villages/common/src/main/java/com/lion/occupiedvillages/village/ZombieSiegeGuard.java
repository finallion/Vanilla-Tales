package com.lion.occupiedvillages.village;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.Map;
import java.util.WeakHashMap;

/// Mirrors vanilla's own player pick for a zombie siege, then checks that player's own position.
public final class ZombieSiegeGuard {
    private static final int CACHE_TICKS = 100;

    private static final Map<ServerWorld, Long> cachedAtTick = new WeakHashMap<>();
    private static final Map<ServerWorld, Boolean> cachedResult = new WeakHashMap<>();

    private ZombieSiegeGuard() {}

    public static boolean blocksSiege(ServerWorld world) {
        long now = world.getTime();
        Long cachedAt = cachedAtTick.get(world);

        if (cachedAt != null && now - cachedAt < CACHE_TICKS) {
            return cachedResult.getOrDefault(world, false);
        }

        boolean blocked = computeBlocksSiege(world);
        cachedAtTick.put(world, now);
        cachedResult.put(world, blocked);
        return blocked;
    }

    private static boolean computeBlocksSiege(ServerWorld world) {
        for (PlayerEntity player : world.getPlayers()) {
            if (player.isSpectator()) {
                continue;
            }

            BlockPos pos = player.getBlockPos();

            if (!world.isNearOccupiedPointOfInterest(pos) || world.getBiome(pos).isIn(BiomeTags.WITHOUT_ZOMBIE_SIEGES)) {
                continue;
            }

            return VillageState.get(world).isInsideOccupiedVillage(pos);
        }
        return false;
    }
}
