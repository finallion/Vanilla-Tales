package com.lion.occupiedvillages.mixin;

import com.lion.occupiedvillages.access.CaptiveMark;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.raid.RaiderEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/// Illagers never pick a captive as a target, occupied or not.
@Mixin(LivingEntity.class)
public abstract class LivingEntityCanTargetMixin {

    @Inject(method = "canTarget(Lnet/minecraft/entity/LivingEntity;)Z", at = @At("HEAD"), cancellable = true)
    private void occupiedVillages$ignoreCaptives(LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof RaiderEntity && target instanceof CaptiveMark mark && mark.occupiedVillages$isCaptive()) {
            cir.setReturnValue(false);
        }
    }
}
