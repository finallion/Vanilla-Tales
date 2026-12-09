package com.lion.occupiedvillages.goal;

import com.lion.occupiedvillages.access.GarrisonMark;
import com.lion.occupiedvillages.village.GarrisonRole;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.math.BlockPos;

import java.util.EnumSet;

/// Keeps a guard inside its village perimeter and the leader at its post, only when garrison-marked.
public class GarrisonGuardGoal extends Goal {
    private static final double LEADER_POST_RADIUS = 4.0;

    private final MobEntity mob;
    private final GarrisonMark mark;

    public GarrisonGuardGoal(MobEntity mob) {
        this.mob = mob;
        this.mark = (GarrisonMark) mob;
        this.setControls(EnumSet.of(Goal.Control.MOVE));
    }

    @Override
    public boolean canStart() {
        if (!this.mark.occupiedVillages$isGarrison() || this.mob.getTarget() != null) {
            return false;
        }

        GarrisonRole role = this.mark.occupiedVillages$getRole();

        if (role == GarrisonRole.PATROL) {
            return false;
        }

        if (role == GarrisonRole.LEADER) {
            return !this.mob.getBlockPos().isWithinDistance(this.mark.occupiedVillages$getPost(), LEADER_POST_RADIUS);
        }

        return this.isOutsidePerimeter();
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

    /// A perimeter that was never stored counts as no limit.
    private boolean isOutsidePerimeter() {
        BlockPos min = this.mark.occupiedVillages$getPerimeterMin();
        BlockPos max = this.mark.occupiedVillages$getPerimeterMax();

        if (min.equals(BlockPos.ORIGIN) && max.equals(BlockPos.ORIGIN)) {
            return false;
        }

        BlockPos pos = this.mob.getBlockPos();
        return pos.getX() < min.getX() || pos.getX() > max.getX() || pos.getZ() < min.getZ() || pos.getZ() > max.getZ();
    }
}
