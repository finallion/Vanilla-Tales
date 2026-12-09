package com.lion.occupiedvillages.village;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;

/// A deterministic per-village-start roll, so the same seed and position always agree.
public final class OccupationRoll {
    private OccupationRoll() {}

    public static boolean shouldOccupy(long seed, ChunkPos pos, double chance) {
        long hash = seed ^ pos.pack() * 0x9E3779B97F4A7C15L;
        return RandomSource.create(hash).nextFloat() < chance;
    }
}
