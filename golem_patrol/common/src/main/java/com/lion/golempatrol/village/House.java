package com.lion.golempatrol.village;

import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.Nullable;

/// One cluster of beds, with the door and standing spot a night guard uses.
public record House(BlockPos centroid, int bedCount, @Nullable BlockPos doorPos, BlockPos guardSpot) {
}
