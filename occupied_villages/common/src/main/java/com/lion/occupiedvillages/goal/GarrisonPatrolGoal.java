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
    private int cornerIndex;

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
        if (!(this.mob.getWorld() instanceof ServerWorld world)) return;
        BlockPos min = this.mark.occupiedVillages$getPerimeterMin();
        BlockPos max = this.mark.occupiedVillages$getPerimeterMax();
        int x = (this.cornerIndex & 1) == 0 ? min.getX() : max.getX();
        int z = (this.cornerIndex & 2) == 0 ? min.getZ() : max.getZ();
        this.cornerIndex = (this.cornerIndex + 1) % 4;
        int chunkX = x >> 4;
        int chunkZ = z >> 4;
        if (!world.getChunkManager().isChunkLoaded(chunkX, chunkZ)) return;
        int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z);
        this.mob.getNavigation().startMovingTo(x + 0.5, y, z + 0.5, 1.0);
    }
}
