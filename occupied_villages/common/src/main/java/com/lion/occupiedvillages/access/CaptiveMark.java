package com.lion.occupiedvillages.access;

import net.minecraft.server.world.ServerWorld;

public interface CaptiveMark {
    long occupiedVillages$getCaptiveVillage();

    void occupiedVillages$setCaptiveVillage(long villageKey);

    boolean occupiedVillages$isCaptive();

    void occupiedVillages$tryRelease(ServerWorld world);
}
