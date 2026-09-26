package com.lion.golempatrol.goal;

import com.lion.golempatrol.village.NaturalVillage;
import com.lion.golempatrol.village.VillageLayout;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.EnumSet;
import java.util.List;

/// Walks the golem's arc of the village hull back and forth during the day.
public class PatrolGoal extends Goal {
    private static final double SPEED = 0.6;
    private static final double REACH_DISTANCE = 3.0;
    private static final double REACH_DISTANCE_SQ = REACH_DISTANCE * REACH_DISTANCE;
    private static final int STUCK_TICKS = 400;
    private static final int PROGRESS_WINDOW = 60;
    private static final double PROGRESS_MIN_DELTA = 1.0;
    private static final int REFRESH_INTERVAL = 100;
    private static final int CHECK_INTERVAL = 30;

    private final IronGolemEntity golem;
    private List<BlockPos> waypoints = List.of();
    private int index;
    private int direction = 1;
    private long waypointStartTick;
    private long lastRefreshTick;
    private long nextCheckTick;
    private double progressReferenceDistance;
    private long nextProgressCheckTick;

    public PatrolGoal(IronGolemEntity golem) {
        this.golem = golem;
        this.setControls(EnumSet.of(Control.MOVE));
    }

    @Override
    public boolean canStart() {
        if (!this.golem.getWorld().isDay()) return false;
        if (!(this.golem.getWorld() instanceof ServerWorld world)) return false;
        if (!VillageLayout.hasDayCycle(world)) return false;
        long time = world.getTime();
        if (time < this.nextCheckTick) return false;
        this.nextCheckTick = time + CHECK_INTERVAL;
        if (!NaturalVillage.isInside(world, this.golem.getBlockPos())) return false;
        this.refresh(world);
        return this.waypoints.size() >= 2;
    }

    @Override
    public boolean shouldContinue() {
        return this.golem.getWorld().isDay() && this.waypoints.size() >= 2;
    }

    @Override
    public void start() {
        long time = this.golem.getWorld().getTime();
        this.waypointStartTick = time;
        this.lastRefreshTick = time;
        this.resetProgressTracking(time);
        WaterAvoidance.apply(this.golem);
        this.moveToCurrentWaypoint();
    }

    @Override
    public void stop() {
        this.golem.getNavigation().stop();
        WaterAvoidance.clear(this.golem);
    }

    @Override
    public void tick() {
        long time = this.golem.getWorld().getTime();
        if (time - this.lastRefreshTick >= REFRESH_INTERVAL) {
            this.lastRefreshTick = time;
            if (this.golem.getWorld() instanceof ServerWorld world) {
                this.refresh(world);
            }
        }
        if (this.waypoints.size() < 2) return;

        BlockPos target = this.waypoints.get(this.index);
        double distance = Math.sqrt(this.golem.getBlockPos().getSquaredDistance(target));
        if (distance <= REACH_DISTANCE || time - this.waypointStartTick > STUCK_TICKS || this.isStuck(time, distance)) {
            this.advance();
            this.moveToCurrentWaypoint();
        } else if (this.golem.getNavigation().isIdle()) {
            this.moveToCurrentWaypoint();
        }
    }

    /// No progress towards the waypoint for a few seconds means the golem is stuck, likely on a corner.
    private boolean isStuck(long time, double distance) {
        if (time < this.nextProgressCheckTick) return false;
        boolean stuck = this.progressReferenceDistance - distance < PROGRESS_MIN_DELTA;
        this.progressReferenceDistance = distance;
        this.nextProgressCheckTick = time + PROGRESS_WINDOW;
        return stuck;
    }

    private void resetProgressTracking(long time) {
        this.progressReferenceDistance = Double.MAX_VALUE;
        this.nextProgressCheckTick = time + PROGRESS_WINDOW;
    }

    private void moveToCurrentWaypoint() {
        if (this.waypoints.size() < 2) return;
        BlockPos target = this.waypoints.get(this.index);
        this.golem.getNavigation().startMovingTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, SPEED);
    }

    private void advance() {
        long time = this.golem.getWorld().getTime();
        this.waypointStartTick = time;
        this.resetProgressTracking(time);
        int size = this.waypoints.size();
        if (this.direction == 0) {
            this.index = (this.index + 1) % size;
            return;
        }
        this.index += this.direction;
        if (this.index >= size - 1) {
            this.index = size - 1;
            this.direction = -1;
        } else if (this.index <= 0) {
            this.index = 0;
            this.direction = 1;
        }
    }

    private void refresh(ServerWorld world) {
        VillageLayout layout = VillageLayout.forGolem(world, this.golem);
        if (layout == null) return;
        if (!layout.hasBell()) {
            this.waypoints = List.of();
            return;
        }
        List<IronGolemEntity> golems = VillageLayout.golemsInVillage(world, layout.center());
        int count = Math.max(1, golems.size());
        int myIndex = Math.max(0, golems.indexOf(this.golem));
        List<BlockPos> next = layout.sector(myIndex, count);
        if (!next.equals(this.waypoints)) {
            this.waypoints = next;
            this.index = Math.min(this.index, Math.max(0, next.size() - 1));
            this.waypointStartTick = world.getTime();
        }
        this.direction = count <= 1 ? 0 : (this.direction == 0 ? 1 : this.direction);
    }
}
