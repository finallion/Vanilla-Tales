package com.lion.pacifiedoutposts.mixin;

import com.lion.pacifiedoutposts.config.PacifiedOutpostsConfig;
import com.lion.pacifiedoutposts.state.OutpostState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.level.NaturalSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NaturalSpawner.class)
public abstract class SpawnHelperMixin {
    @Inject(
            method = "isValidPositionForMob(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Mob;D)Z",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void pacifiedOutposts$blockRaiders(
            ServerLevel world,
            Mob entity,
            double squaredDistance,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (!(entity instanceof Raider) || !PacifiedOutpostsConfig.get().enabled) {
            return;
        }

        if (OutpostState.get(world).blocksRaiderSpawnsAt(entity.blockPosition())) {
            cir.setReturnValue(false);
        }
    }
}
