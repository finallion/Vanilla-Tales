package com.lion.illagerscouts.goal;

import com.lion.illagerscouts.access.ScoutData;
import com.lion.illagerscouts.village.ForecastService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.monster.illager.Pillager;

public final class ScoutFleeGoal<T extends LivingEntity> extends AvoidEntityGoal<T> {
    private final Pillager scout;

    public ScoutFleeGoal(Pillager scout, Class<T> fleeFromType, float fleeDistance) {
        super(scout, fleeFromType, fleeDistance, 1.0, 1.3);
        this.scout = scout;
    }

    @Override
    public boolean canUse() {
        return ((ScoutData) scout).illagerScouts$getBell() != null && super.canUse();
    }

    @Override
    public void stop() {
        super.stop();

        if (scout.level() instanceof ServerLevel world) {
            ForecastService.handleFleeEnded(world, scout);
        }
    }
}
