package com.lion.raidaftermath.mixin;

import com.lion.raidaftermath.recording.DamageRecorder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.BreakDoorGoal;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BreakDoorGoal.class)
public abstract class BreakDoorGoalMixin {
    @Inject(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"
            )
    )
    private void raidaftermath$recordDoorHalves(CallbackInfo ci) {
        DoorInteractGoalAccessor accessor = (DoorInteractGoalAccessor) this;
        Level world = accessor.raidaftermath$getMob().level();

        if (world instanceof ServerLevel serverWorld) {
            DamageRecorder.recordRaidWindowBlock(serverWorld, accessor.raidaftermath$getDoorPos());
        }
    }
}
