package com.lion.occupiedvillages.village;

import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.random.Random;

/// A deterministic per-village-start roll, so the same seed and position always agree.
public final class OccupationRoll {
    private OccupationRoll() {}

    public static boolean shouldOccupy(long seed, ChunkPos pos, double chance) {
        long hash = seed ^ pos.toLong() * 0x9E3779B97F4A7C15L;
        return Random.create(hash).nextFloat() < chance;
    }
}
