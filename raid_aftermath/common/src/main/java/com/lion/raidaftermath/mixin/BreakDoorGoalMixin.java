package com.lion.raidaftermath.mixin;

import com.lion.raidaftermath.recording.DamageRecorder;
import com.lion.raidaftermath.recording.DropSuppression;
import net.minecraft.entity.ai.goal.BreakDoorGoal;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Set;

@Mixin(BreakDoorGoal.class)
public abstract class BreakDoorGoalMixin {
    @Unique
    private boolean raidaftermath$suppressing;

    @Inject(method = "tick", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;removeBlock(Lnet/minecraft/util/math/BlockPos;Z)Z"))
    private void raidaftermath$recordDoorHalves(CallbackInfo ci) {
        raidaftermath$suppressing = false;
        DoorInteractGoalAccessor accessor = (DoorInteractGoalAccessor) this;
        World world = accessor.raidaftermath$getMob().getWorld();
        if (!(world instanceof ServerWorld serverWorld)) return;
        Set<Long> positions = DamageRecorder.recordDoorBreak(serverWorld, accessor.raidaftermath$getDoorPos());
        if (positions.isEmpty()) return;
        DropSuppression.begin(serverWorld);
        DropSuppression.addAll(positions);
        raidaftermath$suppressing = true;
    }

    @Inject(method = "tick", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;removeBlock(Lnet/minecraft/util/math/BlockPos;Z)Z", shift = At.Shift.AFTER))
    private void raidaftermath$endDoorSuppression(CallbackInfo ci) {
        if (!raidaftermath$suppressing) return;
        raidaftermath$suppressing = false;
        DropSuppression.end();
    }
}
