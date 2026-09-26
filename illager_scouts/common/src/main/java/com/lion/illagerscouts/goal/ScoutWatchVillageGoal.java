package com.lion.illagerscouts.goal;

import com.lion.illagerscouts.access.ScoutData;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.mob.PillagerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

import java.util.EnumSet;

public final class ScoutWatchVillageGoal extends Goal {
    private static final double RETURN_DISTANCE = 6.0;
    private static final float BODY_TURN_SPEED = 10.0F;
    private final PillagerEntity scout;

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
    }

    @Override
    public void tick() {
        ScoutData data = (ScoutData) scout;
        BlockPos bell = data.illagerScouts$getBell();
        scout.getLookControl().lookAt(bell.getX() + 0.5, bell.getY() + 1.0, bell.getZ() + 0.5);
        scout.setBodyYaw(turnToward(scout.bodyYaw, targetYaw(bell), BODY_TURN_SPEED));
        BlockPos post = data.illagerScouts$getPost();
        if (post == null || !scout.getNavigation().isIdle()) {
            return;
        }
        if (scout.getWorld().getTime() < data.illagerScouts$getReturnCooldownUntil()) {
            return;
        }
        if (scout.squaredDistanceTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5) > RETURN_DISTANCE * RETURN_DISTANCE) {
            scout.getNavigation().startMovingTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, 1.0);
        }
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
