package com.lion.raidaftermath.mixin;

import com.lion.raidaftermath.recording.DamageRecorder;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Ravager.class)
public abstract class RavagerEntityMixin {
    @ModifyVariable(
            method = "aiStep",
            ordinal = 0,
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerLevel;destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;)Z"
            )
    )
    private BlockPos raidaftermath$recordRavagerBreak(BlockPos pos) {
        Level world = ((Ravager) (Object) this).level();

        if (world instanceof ServerLevel serverWorld) {
            DamageRecorder.recordRaidWindowBlock(serverWorld, pos);
        }

        return pos;
    }
}
