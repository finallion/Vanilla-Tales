package com.lion.golempatrol.goal;

import net.minecraft.entity.ai.pathing.PathNodeType;
import net.minecraft.entity.passive.IronGolemEntity;

/// Blocks water path nodes while a village goal drives the golem, so it never wades in.
final class WaterAvoidance {
    private WaterAvoidance() {}

    static void apply(IronGolemEntity golem) {
        golem.setPathfindingPenalty(PathNodeType.WATER, -1.0F);
    }

    static void clear(IronGolemEntity golem) {
        golem.setPathfindingPenalty(PathNodeType.WATER, PathNodeType.WATER.getDefaultPenalty());
    }
}
