package com.lion.occupiedvillages.mixin;

import com.lion.occupiedvillages.village.ZombieSiegeGuard;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.VillageSiege;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/// Keeps a vanilla zombie siege out of a village this mod still occupies.
@Mixin(VillageSiege.class)
public abstract class ZombieSiegeManagerCancelMixin {

    @Inject(method = "tryToSetupSiege(Lnet/minecraft/server/level/ServerLevel;)Z", at = @At("HEAD"), cancellable = true)
    private void occupiedVillages$blockSiegeInOccupiedVillage(ServerLevel world, CallbackInfoReturnable<Boolean> cir) {
        if (ZombieSiegeGuard.blocksSiege(world)) {
            cir.setReturnValue(false);
        }
    }
}
