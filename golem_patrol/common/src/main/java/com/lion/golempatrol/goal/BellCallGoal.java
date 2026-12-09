package com.lion.golempatrol.goal;

import com.lion.golempatrol.access.BellCall;
import com.lion.golempatrol.access.GolemBellCallAccess;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

public class BellCallGoal extends Goal {
    private static final double SPEED = 1.0;
    private static final double ARRIVE_DISTANCE_SQ = 3.0 * 3.0;

    private final IronGolemEntity golem;
    private final Progress progress = new Progress();

    public BellCallGoal(IronGolemEntity golem) {
        this.golem = golem;
        this.setControls(EnumSet.of(Control.MOVE));
    }

    @Override
    public boolean canStart() {
        BellCall call = this.access().golempatrol$getBellCall();

        if (call == null) {
            return false;
        }

        if (this.golem.getEntityWorld().getTime() >= call.expiryTick()) {
            this.access().golempatrol$clearBellCall();
            return false;
        }

        return this.golem.getTarget() == null;
    }

    @Override
    public boolean shouldContinue() {
        BellCall call = this.access().golempatrol$getBellCall();

        if (call == null || this.golem.getTarget() != null || this.golem.getEntityWorld().getTime() >= call.expiryTick()) {
            return false;
        }

        return this.golem.getBlockPos().getSquaredDistance(this.callTarget(call)) > ARRIVE_DISTANCE_SQ;
    }

    @Override
    public void start() {
        this.progress.reset(this.golem.getEntityWorld().getTime());
        WaterAvoidance.apply(this.golem);
        this.moveToTarget();
    }

    @Override
    public void tick() {
        BellCall call = this.access().golempatrol$getBellCall();

        if (call == null) {
            return;
        }

        double distance = Math.sqrt(this.golem.getBlockPos().getSquaredDistance(this.callTarget(call)));

        if (this.progress.isStuck(distance, this.golem.getEntityWorld().getTime())) {
            this.access().golempatrol$clearBellCall();
        } else if (this.golem.getNavigation().isIdle()) {
            this.moveToTarget();
        }
    }

    @Override
    public void stop() {
        this.golem.getNavigation().stop();
        WaterAvoidance.clear(this.golem);
        this.access().golempatrol$clearBellCall();
    }

    private void moveToTarget() {
        BellCall call = this.access().golempatrol$getBellCall();

        if (call == null) {
            return;
        }

        BlockPos pos = this.callTarget(call);
        this.golem.getNavigation().startMovingTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, SPEED);
    }

    private BlockPos callTarget(BellCall call) {
        Entity ringer = this.resolveRinger(call);
        return ringer != null ? ringer.getBlockPos() : call.bellPos();
    }

    @Nullable
    private Entity resolveRinger(BellCall call) {
        if (call.ringerUuid() == null) {
            return null;
        }

        if (!(this.golem.getEntityWorld() instanceof ServerWorld world)) {
            return null;
        }

        Entity ringer = world.getEntity(call.ringerUuid());
        return ringer != null && !ringer.isRemoved() ? ringer : null;
    }

    private GolemBellCallAccess access() {
        return (GolemBellCallAccess) this.golem;
    }
}
