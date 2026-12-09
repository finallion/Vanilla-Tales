package com.lion.occupiedvillages.access;

import net.minecraft.server.level.ServerLevel;

public interface CaptiveMark {
    long occupiedVillages$getCaptiveVillage();

    void occupiedVillages$setCaptiveVillage(long villageKey);

    boolean occupiedVillages$isCaptive();

    void occupiedVillages$tryRelease(ServerLevel world);
}
