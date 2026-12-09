package com.lion.raidaftermath.mixin;

import com.lion.raidaftermath.recording.DamageRecorder;
import net.minecraft.entity.mob.RavagerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(RavagerEntity.class)
public abstract class RavagerEntityMixin {
    @ModifyVariable(
            method = "tickMovement",
            ordinal = 0,
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/world/ServerWorld;breakBlock(Lnet/minecraft/util/math/BlockPos;ZLnet/minecraft/entity/Entity;)Z"
            )
    )
    private BlockPos raidaftermath$recordRavagerBreak(BlockPos pos) {
        World world = ((RavagerEntity) (Object) this).getEntityWorld();

        if (world instanceof ServerWorld serverWorld) {
            DamageRecorder.recordRaidWindowBlock(serverWorld, pos);
        }

        return pos;
    }
}
