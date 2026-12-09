package com.lion.pacifiedoutposts.mixin;

import com.lion.pacifiedoutposts.config.PacifiedOutpostsConfig;
import com.lion.pacifiedoutposts.state.OutpostState;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.raid.RaiderEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.SpawnHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SpawnHelper.class)
public abstract class SpawnHelperMixin {
    @Inject(
            method = "isValidSpawn(Lnet/minecraft/server/world/ServerWorld;Lnet/minecraft/entity/mob/MobEntity;D)Z",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void pacifiedOutposts$blockRaiders(
            ServerWorld world,
            MobEntity entity,
            double squaredDistance,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (!(entity instanceof RaiderEntity) || !PacifiedOutpostsConfig.get().enabled) {
            return;
        }

        if (OutpostState.get(world).blocksRaiderSpawnsAt(entity.getBlockPos())) {
            cir.setReturnValue(false);
        }
    }
}
