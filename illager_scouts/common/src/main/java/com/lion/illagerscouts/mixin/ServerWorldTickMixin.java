package com.lion.illagerscouts.mixin;

import com.lion.illagerscouts.village.ForecastService;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

@Mixin(ServerWorld.class)
public abstract class ServerWorldTickMixin {
    @Unique
    private static final int TICK_INTERVAL = 20;

    @Inject(method = "tick", at = @At("TAIL"))
    private void illagerScouts$tickForecasts(BooleanSupplier shouldKeepTicking, CallbackInfo ci) {
        ServerWorld world = (ServerWorld) (Object) this;
        if (world.getRegistryKey() != World.OVERWORLD || world.getTime() % TICK_INTERVAL != 0) {
            return;
        }
        ForecastService.tickForecasts(world);
    }
}
