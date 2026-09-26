package com.lion.golempatrol.goal;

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
    private static final double REACH_DISTANCE_SQ = 3.0 * 3.0;
    private static final int STUCK_TICKS = 400;
    private static final int REFRESH_INTERVAL = 100;
    private static final int CHECK_INTERVAL = 30;

    private final IronGolemEntity golem;
    private List<BlockPos> waypoints = List.of();
    private int index;
    private int direction = 1;
    private long waypointStartTick;
    private long lastRefreshTick;
    private long nextCheckTick;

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
        this.moveToCurrentWaypoint();
    }

    @Override
    public void stop() {
        this.golem.getNavigation().stop();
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
        if (this.golem.getBlockPos().getSquaredDistance(target) <= REACH_DISTANCE_SQ || time - this.waypointStartTick > STUCK_TICKS) {
            this.advance();
            this.moveToCurrentWaypoint();
        } else if (this.golem.getNavigation().isIdle()) {
            this.moveToCurrentWaypoint();
        }
    }

    private void moveToCurrentWaypoint() {
        if (this.waypoints.size() < 2) return;
        BlockPos target = this.waypoints.get(this.index);
        this.golem.getNavigation().startMovingTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, SPEED);
    }

    private void advance() {
        this.waypointStartTick = this.golem.getWorld().getTime();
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
