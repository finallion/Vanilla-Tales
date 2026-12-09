package com.lion.occupiedvillages.village;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.player.Player;

/// Mirrors vanilla's own player pick for a zombie siege, then checks that player's own position.
public final class ZombieSiegeGuard {
    private static final int CACHE_TICKS = 100;

    private static final Map<ServerLevel, Long> cachedAtTick = new WeakHashMap<>();
    private static final Map<ServerLevel, Boolean> cachedResult = new WeakHashMap<>();

    private ZombieSiegeGuard() {}

    public static boolean blocksSiege(ServerLevel world) {
        long now = world.getGameTime();
        Long cachedAt = cachedAtTick.get(world);

        if (cachedAt != null && now - cachedAt < CACHE_TICKS) {
            return cachedResult.getOrDefault(world, false);
        }

        boolean blocked = computeBlocksSiege(world);
        cachedAtTick.put(world, now);
        cachedResult.put(world, blocked);
        return blocked;
    }

    private static boolean computeBlocksSiege(ServerLevel world) {
        for (Player player : world.players()) {
            if (player.isSpectator()) {
                continue;
            }

            BlockPos pos = player.blockPosition();

            if (!world.isVillage(pos) || world.getBiome(pos).is(BiomeTags.WITHOUT_ZOMBIE_SIEGES)) {
                continue;
            }

            return VillageState.get(world).isInsideOccupiedVillage(pos);
        }
        return false;
    }
}
