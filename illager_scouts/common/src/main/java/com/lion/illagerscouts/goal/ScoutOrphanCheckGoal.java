package com.lion.illagerscouts.goal;

import com.lion.illagerscouts.access.ScoutData;
import com.lion.illagerscouts.village.ForecastService;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.mob.PillagerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.EnumSet;

/// Has no controls, so it runs beside every movement goal.
public final class ScoutOrphanCheckGoal extends Goal {
    private static final int ORPHAN_CHECK_INTERVAL = 100;
    private final PillagerEntity scout;

    public ScoutOrphanCheckGoal(PillagerEntity scout) {
        this.scout = scout;
        this.setControls(EnumSet.noneOf(Control.class));
    }

    @Override
    public boolean canStart() {
        return true;
    }

    @Override
    public boolean shouldContinue() {
        return true;
    }

    @Override
    public boolean shouldRunEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (scout.age % ORPHAN_CHECK_INTERVAL != 0) {
            return;
        }

        BlockPos bell = ((ScoutData) scout).illagerScouts$getBell();

        if (bell == null || !(scout.getEntityWorld() instanceof ServerWorld world)) {
            return;
        }

        ForecastService.removeIfOrphaned(world, scout, bell);
    }
}
