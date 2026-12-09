package com.lion.raidaftermath.mixin;

import com.lion.raidaftermath.recording.DamageRecorder;
import net.minecraft.entity.ai.goal.BreakDoorGoal;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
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
                    target = "Lnet/minecraft/world/World;removeBlock(Lnet/minecraft/util/math/BlockPos;Z)Z"
            )
    )
    private void raidaftermath$recordDoorHalves(CallbackInfo ci) {
        DoorInteractGoalAccessor accessor = (DoorInteractGoalAccessor) this;
        World world = accessor.raidaftermath$getMob().getEntityWorld();

        if (world instanceof ServerWorld serverWorld) {
            DamageRecorder.recordRaidWindowBlock(serverWorld, accessor.raidaftermath$getDoorPos());
        }
    }
}
