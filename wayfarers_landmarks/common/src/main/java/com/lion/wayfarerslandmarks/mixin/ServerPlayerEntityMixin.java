package com.lion.wayfarerslandmarks.mixin;

import com.lion.wayfarerslandmarks.structure.LandmarkManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// Fires on every portal or command driven dimension change, no loader event covers every source of it.
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerEntityMixin {

    @Inject(method = "triggerDimensionChangeTriggers", at = @At("TAIL"))
    private void wayfarersLandmarks$clearPinOnWorldChange(ServerLevel origin, CallbackInfo ci) {
        LandmarkManager.clearPin((ServerPlayer) (Object) this);
    }
}
