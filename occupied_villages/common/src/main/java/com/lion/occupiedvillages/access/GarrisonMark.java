package com.lion.occupiedvillages.access;

import com.lion.occupiedvillages.village.GarrisonRole;
import net.minecraft.util.math.BlockPos;

public interface GarrisonMark {
    boolean occupiedVillages$isGarrison();

    long occupiedVillages$getGarrisonVillage();

    BlockPos occupiedVillages$getPost();

    GarrisonRole occupiedVillages$getRole();

    BlockPos occupiedVillages$getPerimeterMin();

    BlockPos occupiedVillages$getPerimeterMax();

    void occupiedVillages$setGarrison(long villageKey, BlockPos post, GarrisonRole role, BlockPos perimeterMin, BlockPos perimeterMax);
}
