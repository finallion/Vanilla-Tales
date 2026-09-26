package com.lion.illagerscouts.goal;

import com.lion.illagerscouts.access.ScoutData;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.FleeEntityGoal;
import net.minecraft.entity.mob.PillagerEntity;

public final class ScoutFleeGoal<T extends LivingEntity> extends FleeEntityGoal<T> {
    private final PillagerEntity scout;

    public ScoutFleeGoal(PillagerEntity scout, Class<T> fleeFromType, float fleeDistance) {
        super(scout, fleeFromType, fleeDistance, 1.0, 1.3);
        this.scout = scout;
    }

    @Override
    public boolean canStart() {
        return ((ScoutData) scout).illagerScouts$getBell() != null && super.canStart();
    }
}
