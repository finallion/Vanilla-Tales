package com.lion.zombiesieges.mixin;

import com.lion.zombiesieges.siege.SiegeManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

@Mixin(ServerWorld.class)
public abstract class ServerWorldTickMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void zombiesieges$tickSieges(BooleanSupplier shouldKeepTicking, CallbackInfo ci) {
        ServerWorld world = (ServerWorld) (Object) this;
        if (world.getRegistryKey() == World.OVERWORLD) {
            SiegeManager.tickOverworld(world);
        }
    }
}
