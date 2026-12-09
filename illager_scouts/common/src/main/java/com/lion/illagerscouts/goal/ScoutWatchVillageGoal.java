package com.lion.illagerscouts.goal;

import com.lion.illagerscouts.access.ScoutData;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.illager.Pillager;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

public final class ScoutWatchVillageGoal extends Goal {
    private static final double AT_POST_HORIZONTAL_DISTANCE = 3.0;
    private static final double AT_POST_VERTICAL_DISTANCE = 3.0;
    private static final int REPATH_INTERVAL_TICKS = 20;
    private static final int STUCK_TICKS = 200;
    private static final double STUCK_PLAYER_RANGE = 32.0;
    private static final float BODY_TURN_SPEED = 10.0F;
    private final Pillager scout;
    private BlockPos returningToPost;
    private double bestDistanceSquared;
    private long lastProgressTick;
    private long nextRepathTick;

    public ScoutWatchVillageGoal(Pillager scout) {
        this.scout = scout;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return ((ScoutData) scout).illagerScouts$getBell() != null;
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public void start() {
        ScoutData data = (ScoutData) scout;

        if (data.illagerScouts$getPost() == null) {
            data.illagerScouts$setPost(scout.blockPosition());
        }

        returningToPost = null;
        nextRepathTick = 0L;
    }

    @Override
    public void tick() {
        ScoutData data = (ScoutData) scout;
        BlockPos bell = data.illagerScouts$getBell();
        scout.getLookControl().setLookAt(bell.getX() + 0.5, bell.getY() + 1.0, bell.getZ() + 0.5);
        scout.setYBodyRot(turnToward(scout.yBodyRot, targetYaw(bell), BODY_TURN_SPEED));
        BlockPos post = data.illagerScouts$getPost();

        if (post == null || scout.level().getGameTime() < data.illagerScouts$getReturnCooldownUntil()) {
            return;
        }

        if (isAtPost(post)) {
            returningToPost = null;
            return;
        }

        trackProgressToward(post);
        long now = scout.level().getGameTime();

        if (now - lastProgressTick >= STUCK_TICKS && !hasNearbyPlayer()) {
            snapToPost(post);
            return;
        }

        if (scout.getNavigation().isDone() && now >= nextRepathTick) {
            scout.getNavigation().moveTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, 1.0);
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
        long now = scout.level().getGameTime();

        if (!post.equals(returningToPost)) {
            returningToPost = post;
            bestDistanceSquared = Double.MAX_VALUE;
            lastProgressTick = now;
        }

        double distanceSquared = scout.distanceToSqr(post.getX() + 0.5, post.getY(), post.getZ() + 0.5);

        if (distanceSquared < bestDistanceSquared) {
            bestDistanceSquared = distanceSquared;
            lastProgressTick = now;
        }
    }

    private boolean hasNearbyPlayer() {
        return scout.level().getNearestPlayer(scout.getX(), scout.getY(), scout.getZ(), STUCK_PLAYER_RANGE, false) != null;
    }

    private void snapToPost(BlockPos post) {
        Level world = scout.level();
        AABB box = scout.getType().getDimensions().makeBoundingBox(post.getX() + 0.5, post.getY(), post.getZ() + 0.5);

        if (!world.noCollision(scout, box) || !world.getFluidState(post).isEmpty()
            || !world.getFluidState(post.below()).isEmpty()) {
            return;
        }

        scout.getNavigation().stop();
        scout.snapTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, scout.getYRot(), scout.getXRot());
        returningToPost = null;
    }

    private float targetYaw(BlockPos bell) {
        double dx = bell.getX() + 0.5 - scout.getX();
        double dz = bell.getZ() + 0.5 - scout.getZ();
        return (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
    }

    private static float turnToward(float from, float to, float maxChange) {
        float delta = Mth.clamp(Mth.degreesDifference(from, to), -maxChange, maxChange);
        return from + delta;
    }
}
