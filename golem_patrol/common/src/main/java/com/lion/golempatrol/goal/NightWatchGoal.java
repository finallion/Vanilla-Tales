package com.lion.golempatrol.goal;

import com.lion.golempatrol.config.GolemPatrolConfig;
import com.lion.golempatrol.village.Village;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.EnumSet;

/// At night, sends the golem to its post: the bell or the front of a house door.
public class NightWatchGoal extends Goal {
    private static final double SPEED = 0.6;
    private static final double ARRIVE = 2.0;
    private static final double PUSHED_AWAY = 4.0;
    private static final double NEAR_ENOUGH = 6.0;
    private static final int CHECK_INTERVAL = 20;
    private static final int RETRY_TICKS = 100;
    private static final int GIVE_UP_TICKS = 1200;

    private final IronGolemEntity golem;
    private final Progress progress = new Progress();
    private Village village;
    private BlockPos post;
    private boolean moving;
    private BlockPos standPos;
    private long nextCheckTick;
    private long retryAt;

    public NightWatchGoal(IronGolemEntity golem) {
        this.golem = golem;
        this.setControls(EnumSet.of(Control.MOVE, Control.LOOK));
    }

    @Override
    public boolean canStart() {
        if (!GolemPatrolConfig.get().nightWatchEnabled) {
            return false;
        }

        if (!(this.golem.getEntityWorld() instanceof ServerWorld world)) {
            return false;
        }

        long time = world.getTime();

        if (time < this.nextCheckTick || time < this.retryAt) {
            return false;
        }

        this.nextCheckTick = time + CHECK_INTERVAL;

        if (Village.phase(world) != Village.Phase.NIGHT) {
            return false;
        }

        this.village = Village.of(world, this.golem);

        if (this.village == null) {
            return false;
        }

        this.post = this.village.postOf(this.golem);
        return this.post != null;
    }

    @Override
    public boolean shouldContinue() {
        if (!(this.golem.getEntityWorld() instanceof ServerWorld world)) {
            return false;
        }

        long time = world.getTime();

        if (time < this.retryAt) {
            return false;
        }

        if (time >= this.nextCheckTick) {
            this.nextCheckTick = time + CHECK_INTERVAL;

            if (Village.phase(world) != Village.Phase.NIGHT) {
                return false;
            }

            Village current = Village.of(world, this.golem);

            if (current == null || !this.post.equals(current.postOf(this.golem))) {
                return false;
            }
        }

        return true;
    }

    @Override
    public void start() {
        WaterAvoidance.apply(this.golem);
        this.startMoving();
    }

    @Override
    public void stop() {
        this.golem.getNavigation().stop();
        WaterAvoidance.clear(this.golem);
    }

    @Override
    public void tick() {
        long time = this.golem.getEntityWorld().getTime();
        double distance = Math.sqrt(this.golem.getBlockPos().getSquaredDistance(this.post));

        if (this.moving) {
            if (distance <= ARRIVE) {
                this.standStill();
            } else if (this.progress.isStuck(distance, time)) {
                // Close enough counts as the post. From far away, the golem hands the post to another golem.
                if (distance <= NEAR_ENOUGH) {
                    this.standStill();
                } else {
                    this.village.giveUpPost(this.golem, time + GIVE_UP_TICKS);
                    this.retryAt = time + RETRY_TICKS;
                }
            } else if (this.golem.getNavigation().isIdle()) {
                this.golem.getNavigation().startMovingTo(this.post.getX() + 0.5, this.post.getY(), this.post.getZ() + 0.5, SPEED);
            }
        } else if (Math.sqrt(this.golem.getBlockPos().getSquaredDistance(this.standPos)) > PUSHED_AWAY) {
            this.startMoving();
        } else if (!this.post.equals(this.village.bell())) {
            double dx = this.post.getX() - this.village.bell().getX();
            double dz = this.post.getZ() - this.village.bell().getZ();
            double length = Math.max(1.0, Math.sqrt(dx * dx + dz * dz));
            this.golem.getLookControl().lookAt(this.post.getX() + dx / length * 8, this.golem.getEyeY(), this.post.getZ() + dz / length * 8);
        }
    }

    private void startMoving() {
        this.moving = true;
        this.progress.reset(this.golem.getEntityWorld().getTime());
        this.golem.getNavigation().startMovingTo(this.post.getX() + 0.5, this.post.getY(), this.post.getZ() + 0.5, SPEED);
    }

    private void standStill() {
        this.moving = false;
        this.standPos = this.golem.getBlockPos();
        this.golem.getNavigation().stop();
    }
}
