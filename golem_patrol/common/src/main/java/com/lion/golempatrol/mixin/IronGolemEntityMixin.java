package com.lion.golempatrol.mixin;

import com.lion.golempatrol.access.BellCall;
import com.lion.golempatrol.access.GolemBellCallAccess;
import com.lion.golempatrol.config.GolemPatrolConfig;
import com.lion.golempatrol.goal.BellCallGoal;
import com.lion.golempatrol.goal.EscortVillagerGoal;
import com.lion.golempatrol.goal.NightWatchGoal;
import com.lion.golempatrol.goal.PatrolGoal;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.GolemRandomStrollInVillageGoal;
import net.minecraft.world.entity.ai.goal.MoveBackToVillageGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.animal.golem.IronGolem;

@Mixin(IronGolem.class)
public abstract class IronGolemEntityMixin implements GolemBellCallAccess {
    @Unique
    private BellCall golempatrol$bellCall;

    @Inject(method = "registerGoals", at = @At("TAIL"))
    private void golempatrol$addGoals(CallbackInfo ci) {
        IronGolem self = (IronGolem) (Object) this;
        GoalSelector goalSelector = ((MobEntityAccessor) self).golempatrol$getGoalSelector();

        List<Goal> demoted = new ArrayList<>();
        for (WrappedGoal goal : goalSelector.getAvailableGoals()) {
            Goal wrapped = goal.getGoal();

            if (wrapped instanceof MoveBackToVillageGoal || wrapped instanceof GolemRandomStrollInVillageGoal) {
                demoted.add(wrapped);
            }
        }
        for (Goal goal : demoted) {
            goalSelector.removeGoal(goal);
            goalSelector.addGoal(6, goal);
        }

        GolemPatrolConfig config = GolemPatrolConfig.get();

        if (config.bellCallEnabled) {
            goalSelector.addGoal(1, new BellCallGoal(self));
        }

        if (config.escortEnabled) {
            goalSelector.addGoal(3, new EscortVillagerGoal(self));
        }

        if (config.nightWatchEnabled) {
            goalSelector.addGoal(4, new NightWatchGoal(self));
        }

        if (config.patrolEnabled) {
            goalSelector.addGoal(5, new PatrolGoal(self));
        }
    }

    @Override
    public void golempatrol$setBellCall(@Nullable Entity ringer, BlockPos bellPos, long expiryTick) {
        this.golempatrol$bellCall = new BellCall(ringer != null ? ringer.getUUID() : null, bellPos, expiryTick);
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
