package com.lion.wayfarerslandmarks.mixin;

import com.lion.wayfarerslandmarks.structure.LandmarkManager;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

@Mixin(ServerWorld.class)
public abstract class ServerWorldMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void wayfarersLandmarks$tick(BooleanSupplier shouldKeepTicking, CallbackInfo ci) {
        LandmarkManager.tick((ServerWorld) (Object) this);
    }
}
