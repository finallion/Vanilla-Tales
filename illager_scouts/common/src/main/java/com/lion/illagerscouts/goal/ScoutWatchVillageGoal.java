package com.lion.illagerscouts.goal;

import com.lion.illagerscouts.access.ScoutData;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.mob.PillagerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

import java.util.EnumSet;

public final class ScoutWatchVillageGoal extends Goal {
    private static final double AT_POST_HORIZONTAL_DISTANCE = 3.0;
    private static final double AT_POST_VERTICAL_DISTANCE = 3.0;
    private static final int REPATH_INTERVAL_TICKS = 20;
    private static final int STUCK_TICKS = 200;
    private static final double STUCK_PLAYER_RANGE = 32.0;
    private static final float BODY_TURN_SPEED = 10.0F;
    private final PillagerEntity scout;
    private BlockPos returningToPost;
    private double bestDistanceSquared;
    private long lastProgressTick;
    private long nextRepathTick;

    public ScoutWatchVillageGoal(PillagerEntity scout) {
        this.scout = scout;
        this.setControls(EnumSet.of(Control.MOVE, Control.LOOK));
    }

    @Override
    public boolean canStart() {
        return ((ScoutData) scout).illagerScouts$getBell() != null;
    }

    @Override
    public boolean shouldContinue() {
        return canStart();
    }

    @Override
    public void start() {
        ScoutData data = (ScoutData) scout;

        if (data.illagerScouts$getPost() == null) {
            data.illagerScouts$setPost(scout.getBlockPos());
        }

        returningToPost = null;
        nextRepathTick = 0L;
    }

    @Override
    public void tick() {
        ScoutData data = (ScoutData) scout;
        BlockPos bell = data.illagerScouts$getBell();
        scout.getLookControl().lookAt(bell.getX() + 0.5, bell.getY() + 1.0, bell.getZ() + 0.5);
        scout.setBodyYaw(turnToward(scout.bodyYaw, targetYaw(bell), BODY_TURN_SPEED));
        BlockPos post = data.illagerScouts$getPost();

        if (post == null || scout.getEntityWorld().getTime() < data.illagerScouts$getReturnCooldownUntil()) {
            return;
        }

        if (isAtPost(post)) {
            returningToPost = null;
            return;
        }

        trackProgressToward(post);
        long now = scout.getEntityWorld().getTime();

        if (now - lastProgressTick >= STUCK_TICKS && !hasNearbyPlayer()) {
            snapToPost(post);
            return;
        }

        if (scout.getNavigation().isIdle() && now >= nextRepathTick) {
            scout.getNavigation().startMovingTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, 1.0);
            nextRepathTick = now + REPATH_INTERVAL_TICKS;
        }
    }

    private boolean isAtPost(BlockPos post) {
        double dx = scout.getX() - (post.getX() + 0.5);
        double dz = scout.getZ() - (post.getZ() + 0.5);
        double horizontalDistance = Math.sqrt(dx * dx + dz * dz);
        return horizontalDistance <= AT_POST_HORIZONTAL_DISTANCE && Math.abs(scout.getY() - post.getY()) <= AT_POST_VERTICAL_DISTANCE;
    }

    /// Resets the stuck timer when the scout gets closer to the post.
    private void trackProgressToward(BlockPos post) {
        long now = scout.getEntityWorld().getTime();

        if (!post.equals(returningToPost)) {
            returningToPost = post;
            bestDistanceSquared = Double.MAX_VALUE;
            lastProgressTick = now;
        }

        double distanceSquared = scout.squaredDistanceTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5);

        if (distanceSquared < bestDistanceSquared) {
            bestDistanceSquared = distanceSquared;
            lastProgressTick = now;
        }
    }

    private boolean hasNearbyPlayer() {
        return scout.getEntityWorld().getClosestPlayer(scout.getX(), scout.getY(), scout.getZ(), STUCK_PLAYER_RANGE, false) != null;
    }

    private void snapToPost(BlockPos post) {
        World world = scout.getEntityWorld();
        Box box = scout.getType().getDimensions().getBoxAt(post.getX() + 0.5, post.getY(), post.getZ() + 0.5);

        if (!world.isSpaceEmpty(scout, box) || !world.getFluidState(post).isEmpty()
            || !world.getFluidState(post.down()).isEmpty()) {
            return;
        }

        scout.getNavigation().stop();
        scout.refreshPositionAndAngles(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, scout.getYaw(), scout.getPitch());
        returningToPost = null;
    }

    private float targetYaw(BlockPos bell) {
        double dx = bell.getX() + 0.5 - scout.getX();
        double dz = bell.getZ() + 0.5 - scout.getZ();
        return (float) (MathHelper.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
    }

    private static float turnToward(float from, float to, float maxChange) {
        float delta = MathHelper.clamp(MathHelper.subtractAngles(from, to), -maxChange, maxChange);
        return from + delta;
    }
}
