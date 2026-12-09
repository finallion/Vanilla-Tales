package com.lion.occupiedvillages.goal;

import com.lion.occupiedvillages.access.GarrisonMark;
import com.lion.occupiedvillages.village.GarrisonRole;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;

import java.util.EnumSet;

/// Walks the four corners of the village bounding box, only when garrison-marked as a patrol.
public class GarrisonPatrolGoal extends Goal {
    private final MobEntity mob;
    private final GarrisonMark mark;
    private static final double REACHED_DISTANCE = 3.0;
    private static final double MIN_PROGRESS = 2.0;

    private int cornerIndex;
    private double lastDistance = Double.MAX_VALUE;

    public GarrisonPatrolGoal(MobEntity mob) {
        this.mob = mob;
        this.mark = (GarrisonMark) mob;
        this.setControls(EnumSet.of(Goal.Control.MOVE));
    }

    @Override
    public boolean canStart() {
        return this.mark.occupiedVillages$isGarrison()
            && this.mark.occupiedVillages$getRole() == GarrisonRole.PATROL
            && this.mob.getTarget() == null
            && this.mob.getNavigation().isIdle();
    }

    @Override
    public boolean shouldContinue() {
        return this.mob.getTarget() == null && !this.mob.getNavigation().isIdle();
    }

    @Override
    public void start() {
        moveToNextCorner();
    }

    @Override
    public void tick() {
        if (this.mob.getNavigation().isIdle()) {
            moveToNextCorner();
        }
    }

    private void moveToNextCorner() {
        if (!(this.mob.getEntityWorld() instanceof ServerWorld world)) {
            return;
        }

        for (int tries = 0; tries < 4; tries++) {
            BlockPos corner = cornerTarget(world);

            if (corner != null && !isGivenUp(corner)) {
                this.lastDistance = Math.sqrt(horizontalDistanceSq(corner));
                this.mob.getNavigation().startMovingTo(corner.getX() + 0.5, corner.getY(), corner.getZ() + 0.5, 1.0);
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

    private BlockPos cornerTarget(ServerWorld world) {
        BlockPos min = this.mark.occupiedVillages$getPerimeterMin();
        BlockPos max = this.mark.occupiedVillages$getPerimeterMax();
        int x = (this.cornerIndex & 1) == 0 ? min.getX() : max.getX();
        int z = (this.cornerIndex & 2) == 0 ? min.getZ() : max.getZ();

        if (world.getChunkManager().getWorldChunk(x >> 4, z >> 4) == null) {
            return null;
        }

        int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);

        if (!world.getFluidState(new BlockPos(x, y - 1, z)).isEmpty()) {
            return null;
        }

        return new BlockPos(x, y, z);
    }
}
