package com.lion.occupiedvillages.mixin;

import com.lion.occupiedvillages.village.ZombieSiegeGuard;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.village.ZombieSiegeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/// Keeps a vanilla zombie siege out of a village this mod still occupies.
@Mixin(ZombieSiegeManager.class)
public abstract class ZombieSiegeManagerCancelMixin {

    @Inject(method = "spawn(Lnet/minecraft/server/world/ServerWorld;)Z", at = @At("HEAD"), cancellable = true)
    private void occupiedVillages$blockSiegeInOccupiedVillage(ServerWorld world, CallbackInfoReturnable<Boolean> cir) {
        if (ZombieSiegeGuard.blocksSiege(world)) {
            cir.setReturnValue(false);
        }
    }
}
