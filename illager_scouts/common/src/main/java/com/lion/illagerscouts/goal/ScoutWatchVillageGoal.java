package com.lion.illagerscouts.goal;

import com.lion.illagerscouts.access.ScoutData;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.mob.PillagerEntity;
import net.minecraft.util.math.BlockPos;

import java.util.EnumSet;

public final class ScoutWatchVillageGoal extends Goal {
    private static final double RETURN_DISTANCE = 6.0;
    private final PillagerEntity scout;

    public ScoutWatchVillageGoal(PillagerEntity scout) {
        this.scout = scout;
        this.setControls(EnumSet.of(Control.MOVE, Control.LOOK));
    }

    @Override
    public boolean canStart() {
        return ((ScoutData) scout).illagerScouts$getBell() != null;
    }

    @Override
    public boolean shouldContinue() {
        return canStart();
    }

    @Override
    public void start() {
        ScoutData data = (ScoutData) scout;
        if (data.illagerScouts$getPost() == null) {
            data.illagerScouts$setPost(scout.getBlockPos());
        }
    }

    @Override
    public void tick() {
        ScoutData data = (ScoutData) scout;
        BlockPos bell = data.illagerScouts$getBell();
        scout.getLookControl().lookAt(bell.getX() + 0.5, bell.getY() + 1.0, bell.getZ() + 0.5);
        BlockPos post = data.illagerScouts$getPost();
        if (post == null || !scout.getNavigation().isIdle()) {
            return;
        }
        if (scout.squaredDistanceTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5) > RETURN_DISTANCE * RETURN_DISTANCE) {
            scout.getNavigation().startMovingTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, 1.0);
        }
    }
}
