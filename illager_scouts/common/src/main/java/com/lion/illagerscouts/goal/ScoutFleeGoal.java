package com.lion.illagerscouts.goal;

import com.lion.illagerscouts.access.ScoutData;
import net.minecraft.entity.ai.goal.FleeEntityGoal;
import net.minecraft.entity.mob.PillagerEntity;
import net.minecraft.entity.player.PlayerEntity;

public final class ScoutFleeGoal extends FleeEntityGoal<PlayerEntity> {
    private final PillagerEntity scout;

    public ScoutFleeGoal(PillagerEntity scout, float fleeDistance) {
        super(scout, PlayerEntity.class, fleeDistance, 1.0, 1.3);
        this.scout = scout;
    }

    @Override
    public boolean canStart() {
        return ((ScoutData) scout).illagerScouts$getBell() != null && super.canStart();
    }
}
