package com.lion.illagerscouts.goal;

import com.lion.illagerscouts.access.ScoutData;
import com.lion.illagerscouts.village.ForecastService;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.illager.Pillager;

/// Has no controls, so it runs beside every movement goal.
public final class ScoutOrphanCheckGoal extends Goal {
    private static final int ORPHAN_CHECK_INTERVAL = 100;
    private final Pillager scout;

    public ScoutOrphanCheckGoal(Pillager scout) {
        this.scout = scout;
        this.setFlags(EnumSet.noneOf(Flag.class));
    }

    @Override
    public boolean canUse() {
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return true;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (scout.tickCount % ORPHAN_CHECK_INTERVAL != 0) {
            return;
        }

        BlockPos bell = ((ScoutData) scout).illagerScouts$getBell();

        if (bell == null || !(scout.level() instanceof ServerLevel world)) {
            return;
        }

        ForecastService.removeIfOrphaned(world, scout, bell);
    }
}
