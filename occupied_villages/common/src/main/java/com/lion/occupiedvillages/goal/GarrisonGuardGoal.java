package com.lion.occupiedvillages.goal;

import com.lion.occupiedvillages.access.GarrisonMark;
import com.lion.occupiedvillages.village.GarrisonRole;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.math.BlockPos;

import java.util.EnumSet;

/// Keeps a guard or the leader near its spawn post, only when garrison-marked.
public class GarrisonGuardGoal extends Goal {
    private final MobEntity mob;
    private final GarrisonMark mark;

    public GarrisonGuardGoal(MobEntity mob) {
        this.mob = mob;
        this.mark = (GarrisonMark) mob;
        this.setControls(EnumSet.of(Goal.Control.MOVE));
    }

    @Override
    public boolean canStart() {
        if (!this.mark.occupiedVillages$isGarrison() || this.mob.getTarget() != null) return false;
        if (this.mark.occupiedVillages$getRole() == GarrisonRole.PATROL) return false;
        return !this.mob.getBlockPos().isWithinDistance(this.mark.occupiedVillages$getPost(), this.radius());
    }

    @Override
    public boolean shouldContinue() {
        return this.mob.getTarget() == null && !this.mob.getNavigation().isIdle();
    }

    @Override
    public void start() {
        BlockPos post = this.mark.occupiedVillages$getPost();
        this.mob.getNavigation().startMovingTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, 1.0);
    }

    private double radius() {
        return this.mark.occupiedVillages$getRole() == GarrisonRole.LEADER ? 4.0 : 16.0;
    }
}
