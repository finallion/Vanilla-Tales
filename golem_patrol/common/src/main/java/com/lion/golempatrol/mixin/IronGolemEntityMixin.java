package com.lion.golempatrol.mixin;

import com.lion.golempatrol.access.BellCall;
import com.lion.golempatrol.access.GolemBellCallAccess;
import com.lion.golempatrol.config.GolemPatrolConfig;
import com.lion.golempatrol.goal.BellCallGoal;
import com.lion.golempatrol.goal.EscortVillagerGoal;
import com.lion.golempatrol.goal.NightWatchGoal;
import com.lion.golempatrol.goal.PatrolGoal;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.GoalSelector;
import net.minecraft.entity.ai.goal.IronGolemWanderAroundGoal;
import net.minecraft.entity.ai.goal.PrioritizedGoal;
import net.minecraft.entity.ai.goal.WanderAroundPointOfInterestGoal;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@Mixin(IronGolemEntity.class)
public abstract class IronGolemEntityMixin implements GolemBellCallAccess {
    @Unique
    private BellCall golempatrol$bellCall;

    @Inject(method = "initGoals", at = @At("TAIL"))
    private void golempatrol$addGoals(CallbackInfo ci) {
        IronGolemEntity self = (IronGolemEntity) (Object) this;
        GoalSelector goalSelector = ((MobEntityAccessor) self).golempatrol$getGoalSelector();

        List<Goal> demoted = new ArrayList<>();
        for (PrioritizedGoal goal : goalSelector.getGoals()) {
            Goal wrapped = goal.getGoal();

            if (wrapped instanceof WanderAroundPointOfInterestGoal || wrapped instanceof IronGolemWanderAroundGoal) {
                demoted.add(wrapped);
            }
        }
        for (Goal goal : demoted) {
            goalSelector.remove(goal);
            goalSelector.add(6, goal);
        }

        GolemPatrolConfig config = GolemPatrolConfig.get();

        if (config.bellCallEnabled) {
            goalSelector.add(1, new BellCallGoal(self));
        }

        if (config.escortEnabled) {
            goalSelector.add(3, new EscortVillagerGoal(self));
        }

        if (config.nightWatchEnabled) {
            goalSelector.add(4, new NightWatchGoal(self));
        }

        if (config.patrolEnabled) {
            goalSelector.add(5, new PatrolGoal(self));
        }
    }

    @Override
    public void golempatrol$setBellCall(@Nullable Entity ringer, BlockPos bellPos, long expiryTick) {
        this.golempatrol$bellCall = new BellCall(ringer != null ? ringer.getUuid() : null, bellPos, expiryTick);
    }

    @Nullable
    @Override
    public BellCall golempatrol$getBellCall() {
        return this.golempatrol$bellCall;
    }

    @Override
    public void golempatrol$clearBellCall() {
        this.golempatrol$bellCall = null;
    }
}
