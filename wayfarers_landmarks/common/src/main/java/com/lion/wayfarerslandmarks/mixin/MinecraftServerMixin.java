package com.lion.wayfarerslandmarks.mixin;

import com.lion.wayfarerslandmarks.structure.LandmarkScanner;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// Drops the scan cache on server stop so it does not outlive the world.
@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin {
    @Inject(method = "shutdown", at = @At("HEAD"))
    private void wayfarersLandmarks$onShutdown(CallbackInfo ci) {
        LandmarkScanner.clearCache();
    }
}
