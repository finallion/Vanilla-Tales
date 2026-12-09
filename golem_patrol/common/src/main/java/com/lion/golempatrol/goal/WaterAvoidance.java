package com.lion.golempatrol.goal;

import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.level.pathfinder.PathType;

/// Blocks water path nodes while a village goal drives the golem, so it never wades in.
final class WaterAvoidance {
    private WaterAvoidance() {}

    static void apply(IronGolem golem) {
        golem.setPathfindingMalus(PathType.WATER, -1.0F);
    }

    static void clear(IronGolem golem) {
        golem.setPathfindingMalus(PathType.WATER, PathType.WATER.getMalus());
    }
}
