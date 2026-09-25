package com.lion.occupiedvillages.mixin;

import com.lion.occupiedvillages.village.VillageState;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

/// Drives every occupied village's throttled checks once per world tick.
@Mixin(ServerWorld.class)
public abstract class ServerWorldTickMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void occupiedVillages$tick(BooleanSupplier shouldKeepTicking, CallbackInfo ci) {
        ServerWorld self = (ServerWorld) (Object) this;
        VillageState.get(self).tick(self);
    }
}
