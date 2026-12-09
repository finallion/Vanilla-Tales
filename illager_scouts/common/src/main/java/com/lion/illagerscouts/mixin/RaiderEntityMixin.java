package com.lion.illagerscouts.mixin;

import com.lion.illagerscouts.access.ScoutData;
import net.minecraft.entity.mob.PillagerEntity;
import net.minecraft.entity.raid.RaiderEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RaiderEntity.class)
public abstract class RaiderEntityMixin {
    @Inject(method = "hasNoRaid", at = @At("HEAD"), cancellable = true)
    private void illagerScouts$excludeScoutFromPatrols(CallbackInfoReturnable<Boolean> cir) {
        RaiderEntity self = (RaiderEntity) (Object) this;

        if (self instanceof PillagerEntity pillager && ((ScoutData) pillager).illagerScouts$getBell() != null) {
            cir.setReturnValue(false);
        }
    }
}
