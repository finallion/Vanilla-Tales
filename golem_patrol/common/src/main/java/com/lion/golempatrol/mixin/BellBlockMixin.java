package com.lion.golempatrol.mixin;

import com.lion.golempatrol.access.BellCall;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BellBlock;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/// Notifies every iron golem near a bell whenever it rings.
@Mixin(BellBlock.class)
public abstract class BellBlockMixin {
    @Inject(
        method = "attemptToRing(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z",
        at = @At("RETURN")
    )
    private void golempatrol$onRing(@Nullable Entity entity, Level world, BlockPos pos, @Nullable Direction direction, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValue() && world instanceof ServerLevel serverWorld) {
            BellCall.notifyGolems(entity, serverWorld, pos);
        }
    }
}
