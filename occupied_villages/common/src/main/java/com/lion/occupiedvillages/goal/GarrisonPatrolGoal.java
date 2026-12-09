package com.lion.occupiedvillages.goal;

import com.lion.occupiedvillages.access.GarrisonMark;
import com.lion.occupiedvillages.village.GarrisonRole;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.levelgen.Heightmap;

/// Walks the four corners of the village bounding box, only when garrison-marked as a patrol.
public class GarrisonPatrolGoal extends Goal {
    private final Mob mob;
    private final GarrisonMark mark;
    private static final double REACHED_DISTANCE = 3.0;
    private static final double MIN_PROGRESS = 2.0;

    private int cornerIndex;
    private double lastDistance = Double.MAX_VALUE;

    public GarrisonPatrolGoal(Mob mob) {
        this.mob = mob;
        this.mark = (GarrisonMark) mob;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return this.mark.occupiedVillages$isGarrison()
            && this.mark.occupiedVillages$getRole() == GarrisonRole.PATROL
            && this.mob.getTarget() == null
            && this.mob.getNavigation().isDone();
    }

    @Override
    public boolean canContinueToUse() {
        return this.mob.getTarget() == null && !this.mob.getNavigation().isDone();
    }

    @Override
    public void start() {
        moveToNextCorner();
    }

    @Override
    public void tick() {
        if (this.mob.getNavigation().isDone()) {
            moveToNextCorner();
        }
    }

    private void moveToNextCorner() {
        if (!(this.mob.level() instanceof ServerLevel world)) {
            return;
        }

        for (int tries = 0; tries < 4; tries++) {
            BlockPos corner = cornerTarget(world);

            if (corner != null && !isGivenUp(corner)) {
                this.lastDistance = Math.sqrt(horizontalDistanceSq(corner));
                this.mob.getNavigation().moveTo(corner.getX() + 0.5, corner.getY(), corner.getZ() + 0.5, 1.0);
                return;
            }

            this.cornerIndex = (this.cornerIndex + 1) % 4;
            this.lastDistance = Double.MAX_VALUE;
        }
    }

    private boolean isGivenUp(BlockPos corner) {
        double distance = Math.sqrt(horizontalDistanceSq(corner));
        return distance <= REACHED_DISTANCE || distance > this.lastDistance - MIN_PROGRESS;
    }

    private double horizontalDistanceSq(BlockPos corner) {
        double dx = corner.getX() + 0.5 - this.mob.getX();
        double dz = corner.getZ() + 0.5 - this.mob.getZ();
        return dx * dx + dz * dz;
    }

    private BlockPos cornerTarget(ServerLevel world) {
        BlockPos min = this.mark.occupiedVillages$getPerimeterMin();
        BlockPos max = this.mark.occupiedVillages$getPerimeterMax();
        int x = (this.cornerIndex & 1) == 0 ? min.getX() : max.getX();
        int z = (this.cornerIndex & 2) == 0 ? min.getZ() : max.getZ();

        if (world.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) {
            return null;
        }

        int y = world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);

        if (!world.getFluidState(new BlockPos(x, y - 1, z)).isEmpty()) {
            return null;
        }

        return new BlockPos(x, y, z);
    }
}
