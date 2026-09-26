package com.lion.raidaftermath.mixin;

import com.lion.raidaftermath.recording.DamageRecorder;
import com.lion.raidaftermath.recording.DropSuppression;
import net.minecraft.entity.mob.RavagerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RavagerEntity.class)
public abstract class RavagerEntityMixin {
    @Inject(method = "tickMovement", at = @At("HEAD"))
    private void raidaftermath$beginSuppression(CallbackInfo ci) {
        if (((RavagerEntity) (Object) this).getWorld() instanceof ServerWorld serverWorld) {
            DropSuppression.begin(serverWorld);
        }
    }

    /// A leaf at a recorded position must drop nothing, or the villager rebuild dupes it.
    @ModifyVariable(method = "tickMovement", ordinal = 0, require = 0, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/World;breakBlock(Lnet/minecraft/util/math/BlockPos;ZLnet/minecraft/entity/Entity;)Z"))
    private BlockPos raidaftermath$recordRavagerBreak(BlockPos pos) {
        World world = ((RavagerEntity) (Object) this).getWorld();
        if (world instanceof ServerWorld serverWorld && DamageRecorder.recordRaidWindowBlock(serverWorld, pos, true)) {
            DropSuppression.add(pos);
        }
        return pos;
    }

    @Inject(method = "tickMovement", at = @At("TAIL"))
    private void raidaftermath$endSuppression(CallbackInfo ci) {
        DropSuppression.end();
    }
}
