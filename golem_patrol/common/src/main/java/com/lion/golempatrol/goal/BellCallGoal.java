package com.lion.golempatrol.goal;

import com.lion.golempatrol.access.BellCall;
import com.lion.golempatrol.access.GolemBellCallAccess;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.golem.IronGolem;

public class BellCallGoal extends Goal {
    private static final double SPEED = 1.0;
    private static final double ARRIVE_DISTANCE_SQ = 3.0 * 3.0;

    private final IronGolem golem;
    private final Progress progress = new Progress();

    public BellCallGoal(IronGolem golem) {
        this.golem = golem;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        BellCall call = this.access().golempatrol$getBellCall();

        if (call == null) {
            return false;
        }

        if (this.golem.level().getGameTime() >= call.expiryTick()) {
            this.access().golempatrol$clearBellCall();
            return false;
        }

        return this.golem.getTarget() == null;
    }

    @Override
    public boolean canContinueToUse() {
        BellCall call = this.access().golempatrol$getBellCall();

        if (call == null || this.golem.getTarget() != null || this.golem.level().getGameTime() >= call.expiryTick()) {
            return false;
        }

        return this.golem.blockPosition().distSqr(this.callTarget(call)) > ARRIVE_DISTANCE_SQ;
    }

    @Override
    public void start() {
        this.progress.reset(this.golem.level().getGameTime());
        WaterAvoidance.apply(this.golem);
        this.moveToTarget();
    }

    @Override
    public void tick() {
        BellCall call = this.access().golempatrol$getBellCall();

        if (call == null) {
            return;
        }

        double distance = Math.sqrt(this.golem.blockPosition().distSqr(this.callTarget(call)));

        if (this.progress.isStuck(distance, this.golem.level().getGameTime())) {
            this.access().golempatrol$clearBellCall();
        } else if (this.golem.getNavigation().isDone()) {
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
        this.golem.getNavigation().moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, SPEED);
    }

    private BlockPos callTarget(BellCall call) {
        Entity ringer = this.resolveRinger(call);
        return ringer != null ? ringer.blockPosition() : call.bellPos();
    }

    @Nullable
    private Entity resolveRinger(BellCall call) {
        if (call.ringerUuid() == null) {
            return null;
        }

        if (!(this.golem.level() instanceof ServerLevel world)) {
            return null;
        }

        Entity ringer = world.getEntity(call.ringerUuid());
        return ringer != null && !ringer.isRemoved() ? ringer : null;
    }

    private GolemBellCallAccess access() {
        return (GolemBellCallAccess) this.golem;
    }
}
