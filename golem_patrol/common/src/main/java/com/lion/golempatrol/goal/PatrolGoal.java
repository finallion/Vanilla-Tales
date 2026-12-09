package com.lion.golempatrol.goal;

import com.lion.golempatrol.config.GolemPatrolConfig;
import com.lion.golempatrol.village.Village;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.EnumSet;
import java.util.List;

/// Walks the village route from door to door. Half of the golems walk each way round.
public class PatrolGoal extends Goal {
    private static final double SPEED = 0.6;
    private static final double REACH = 2.5;
    private static final int CHECK_INTERVAL = 20;
    private static final int MAX_STUCK_IN_ROW = 3;
    private static final int PAUSE_TICKS = 600;

    private final IronGolemEntity golem;
    private final Progress progress = new Progress();
    private Village village;
    private int index;
    private int direction;
    private int stuckInRow;
    private long nextCheckTick;
    private long pausedUntil;

    public PatrolGoal(IronGolemEntity golem) {
        this.golem = golem;
        this.setControls(EnumSet.of(Control.MOVE));
    }

    @Override
    public boolean canStart() {
        if (!GolemPatrolConfig.get().patrolEnabled) {
            return false;
        }

        if (!(this.golem.getEntityWorld() instanceof ServerWorld world)) {
            return false;
        }

        long time = world.getTime();

        if (time < this.nextCheckTick || time < this.pausedUntil) {
            return false;
        }

        this.nextCheckTick = time + CHECK_INTERVAL;

        if (!this.mayPatrol(world)) {
            return false;
        }

        this.index = this.nearestIndex();
        this.direction = (this.golem.getUuid().getLeastSignificantBits() & 1L) == 0 ? 1 : -1;
        return true;
    }

    @Override
    public boolean shouldContinue() {
        if (!(this.golem.getEntityWorld() instanceof ServerWorld world)) {
            return false;
        }

        long time = world.getTime();

        if (time < this.pausedUntil) {
            return false;
        }

        if (time >= this.nextCheckTick) {
            this.nextCheckTick = time + CHECK_INTERVAL;
            return this.mayPatrol(world);
        }

        return true;
    }

    @Override
    public void start() {
        this.stuckInRow = 0;
        WaterAvoidance.apply(this.golem);
        this.moveToTarget();
    }

    @Override
    public void stop() {
        this.golem.getNavigation().stop();
        WaterAvoidance.clear(this.golem);
    }

    @Override
    public void tick() {
        List<BlockPos> route = this.village.route();

        if (route.size() < 2) {
            return;
        }

        long time = this.golem.getEntityWorld().getTime();
        BlockPos target = route.get(Math.floorMod(this.index, route.size()));
        double distance = Math.sqrt(this.golem.getBlockPos().getSquaredDistance(target));

        if (distance <= REACH) {
            this.stuckInRow = 0;
            this.advance();
        } else if (this.progress.isStuck(distance, time)) {
            this.stuckInRow++;
            // A golem that fails three doors in a row is trapped, for example in an iron farm.
            if (this.stuckInRow >= MAX_STUCK_IN_ROW) {
                this.pausedUntil = time + PAUSE_TICKS;
                this.stuckInRow = 0;
                return;
            }

            this.advance();
        } else if (this.golem.getNavigation().isIdle()) {
            this.golem.getNavigation().startMovingTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, SPEED);
        }
    }

    private boolean mayPatrol(ServerWorld world) {
        Village.Phase phase = Village.phase(world);

        if (phase == null) {
            return false;
        }

        this.village = Village.of(world, this.golem);

        if (this.village == null || this.village.route().size() < 2) {
            return false;
        }

        return phase != Village.Phase.NIGHT || !GolemPatrolConfig.get().nightWatchEnabled || this.village.postOf(this.golem) == null;
    }

    private void advance() {
        this.index = Math.floorMod(this.index + this.direction, this.village.route().size());
        this.moveToTarget();
    }

    private void moveToTarget() {
        List<BlockPos> route = this.village.route();

        if (route.isEmpty()) {
            return;
        }

        BlockPos target = route.get(Math.floorMod(this.index, route.size()));
        this.progress.reset(this.golem.getEntityWorld().getTime());
        this.golem.getNavigation().startMovingTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, SPEED);
    }

    private int nearestIndex() {
        List<BlockPos> route = this.village.route();
        int best = 0;
        double bestSq = Double.MAX_VALUE;
        for (int i = 0; i < route.size(); i++) {
            double distanceSq = this.golem.getBlockPos().getSquaredDistance(route.get(i));

            if (distanceSq < bestSq) {
                bestSq = distanceSq;
                best = i;
            }
        }
        return best;
    }
}
