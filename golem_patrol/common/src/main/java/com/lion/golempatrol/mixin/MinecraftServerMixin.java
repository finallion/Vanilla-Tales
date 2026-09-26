package com.lion.golempatrol.mixin;

import com.lion.golempatrol.goal.EscortVillagerGoal;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// Drops the escort claim cache on server stop so it does not outlive the world.
@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin {
    @Inject(method = "shutdown", at = @At("HEAD"))
    private void golempatrol$onShutdown(CallbackInfo ci) {
        EscortVillagerGoal.clearAll();
    }
}
