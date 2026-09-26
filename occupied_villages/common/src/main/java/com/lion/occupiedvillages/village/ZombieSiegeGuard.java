package com.lion.occupiedvillages.village;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.poi.PointOfInterestStorage;
import net.minecraft.world.poi.PointOfInterestTypes;

import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

/// Mirrors vanilla's own player pick for a zombie siege, then checks that player's nearest bell.
public final class ZombieSiegeGuard {
    private static final int MEETING_SEARCH_RADIUS = 64;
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
            if (player.isSpectator()) continue;
            BlockPos pos = player.getBlockPos();
            if (!world.isNearOccupiedPointOfInterest(pos) || world.getBiome(pos).isIn(BiomeTags.WITHOUT_ZOMBIE_SIEGES)) continue;
            return blocksAtPlayer(world, pos);
        }
        return false;
    }

    /// Checks the player's nearest bell when the search ring is loaded, else the player's own spot.
    private static boolean blocksAtPlayer(ServerWorld world, BlockPos pos) {
        if (!chunksLoaded(world, pos, MEETING_SEARCH_RADIUS)) {
            return VillageState.get(world).isInsideOccupiedVillage(pos);
        }
        Optional<BlockPos> meeting = world.getPointOfInterestStorage().getNearestPosition(
            entry -> entry.matchesKey(PointOfInterestTypes.MEETING), pos, MEETING_SEARCH_RADIUS, PointOfInterestStorage.OccupationStatus.ANY);
        return VillageState.get(world).isInsideOccupiedVillage(meeting.orElse(pos));
    }

    private static boolean chunksLoaded(ServerWorld world, BlockPos center, int radius) {
        int ringRadius = Math.floorDiv(radius, 16) + 1;
        int centerChunkX = center.getX() >> 4;
        int centerChunkZ = center.getZ() >> 4;
        for (int x = centerChunkX - ringRadius; x <= centerChunkX + ringRadius; x++) {
            for (int z = centerChunkZ - ringRadius; z <= centerChunkZ + ringRadius; z++) {
                if (!world.isChunkLoaded(x, z)) return false;
            }
        }
        return true;
    }
}
