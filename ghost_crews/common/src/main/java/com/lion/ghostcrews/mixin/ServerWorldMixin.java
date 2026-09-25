package com.lion.ghostcrews.mixin;

import com.lion.ghostcrews.wreck.WreckManager;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

@Mixin(ServerWorld.class)
public abstract class ServerWorldMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void ghostCrews$tick(BooleanSupplier shouldKeepTicking, CallbackInfo ci) {
        WreckManager.tick((ServerWorld) (Object) this);
    }
}
