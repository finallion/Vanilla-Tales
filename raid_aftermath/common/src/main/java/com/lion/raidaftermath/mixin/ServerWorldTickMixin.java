package com.lion.raidaftermath.mixin;

import com.lion.raidaftermath.config.RaidAftermathConfig;
import com.lion.raidaftermath.state.RaidAftermathState;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

/// Drives raid damage repair every ten ticks, skipped entirely once a dimension has no open record.
@Mixin(ServerWorld.class)
public abstract class ServerWorldTickMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void raidaftermath$repairTick(BooleanSupplier shouldKeepTicking, CallbackInfo ci) {
        ServerWorld self = (ServerWorld) (Object) this;
        if (self.getTime() % 10L != 0L) return;
        RaidAftermathState state = RaidAftermathState.get(self);
        if (state.hasOpenRecords()) state.tick(self, RaidAftermathConfig.get());
    }
}
