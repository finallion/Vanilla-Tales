package com.lion.wayfarerslandmarks.mixin;

import com.lion.wayfarerslandmarks.structure.LandmarkManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// Fires on every portal or command driven dimension change, no loader event covers every source of it.
@Mixin(ServerPlayerEntity.class)
public abstract class ServerPlayerEntityMixin {

    @Inject(method = "worldChanged", at = @At("TAIL"))
    private void wayfarersLandmarks$clearPinOnWorldChange(ServerWorld origin, CallbackInfo ci) {
        LandmarkManager.clearPin((ServerPlayerEntity) (Object) this);
    }
}
