package com.lion.illagerscouts.mixin;

import com.lion.illagerscouts.access.ScoutData;
import com.lion.illagerscouts.village.ForecastService;
import net.minecraft.entity.mob.PillagerEntity;
import net.minecraft.entity.raid.RaiderEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RaiderEntity.class)
public abstract class RaiderEntityMixin {
    @Unique
    private static final int ORPHAN_CHECK_INTERVAL = 100;

    @Inject(method = "hasNoRaid", at = @At("HEAD"), cancellable = true)
    private void illagerScouts$excludeScoutFromPatrols(CallbackInfoReturnable<Boolean> cir) {
        RaiderEntity self = (RaiderEntity) (Object) this;
        if (self instanceof PillagerEntity pillager && ((ScoutData) pillager).illagerScouts$getBell() != null) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "tickMovement", at = @At("HEAD"))
    private void illagerScouts$checkOrphaned(CallbackInfo ci) {
        RaiderEntity self = (RaiderEntity) (Object) this;
        if (!self.isAlive() || !(self instanceof PillagerEntity scout) || self.age % ORPHAN_CHECK_INTERVAL != 0) {
            return;
        }
        BlockPos bell = ((ScoutData) scout).illagerScouts$getBell();
        if (bell == null || !(self.getWorld() instanceof ServerWorld world)) {
            return;
        }
        ForecastService.removeIfOrphaned(world, scout, bell);
    }
}
