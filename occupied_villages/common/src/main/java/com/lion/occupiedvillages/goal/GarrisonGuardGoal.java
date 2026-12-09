package com.lion.occupiedvillages.goal;

import com.lion.occupiedvillages.access.GarrisonMark;
import com.lion.occupiedvillages.village.GarrisonRole;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;

/// Keeps a guard inside its village perimeter and the leader at its post, only when garrison-marked.
public class GarrisonGuardGoal extends Goal {
    private static final double LEADER_POST_RADIUS = 4.0;

    private final Mob mob;
    private final GarrisonMark mark;

    public GarrisonGuardGoal(Mob mob) {
        this.mob = mob;
        this.mark = (GarrisonMark) mob;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (!this.mark.occupiedVillages$isGarrison() || this.mob.getTarget() != null) {
            return false;
        }

        GarrisonRole role = this.mark.occupiedVillages$getRole();

        if (role == GarrisonRole.PATROL) {
            return false;
        }

        if (role == GarrisonRole.LEADER) {
            return !this.mob.blockPosition().closerThan(this.mark.occupiedVillages$getPost(), LEADER_POST_RADIUS);
        }

        return this.isOutsidePerimeter();
    }

    @Override
    public boolean canContinueToUse() {
        return this.mob.getTarget() == null && !this.mob.getNavigation().isDone();
    }

    @Override
    public void start() {
        BlockPos post = this.mark.occupiedVillages$getPost();
        this.mob.getNavigation().moveTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, 1.0);
    }

    /// A perimeter that was never stored counts as no limit.
    private boolean isOutsidePerimeter() {
        BlockPos min = this.mark.occupiedVillages$getPerimeterMin();
        BlockPos max = this.mark.occupiedVillages$getPerimeterMax();

        if (min.equals(BlockPos.ZERO) && max.equals(BlockPos.ZERO)) {
            return false;
        }

        BlockPos pos = this.mob.blockPosition();
        return pos.getX() < min.getX() || pos.getX() > max.getX() || pos.getZ() < min.getZ() || pos.getZ() > max.getZ();
    }
}
