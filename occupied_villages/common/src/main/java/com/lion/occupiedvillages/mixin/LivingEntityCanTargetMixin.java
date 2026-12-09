package com.lion.occupiedvillages.mixin;

import com.lion.occupiedvillages.access.CaptiveMark;
import com.lion.occupiedvillages.access.GarrisonMark;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.raid.RaiderEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/// Illagers never pick a captive as a target, and a garrison member never picks any villager or trader.
@Mixin(LivingEntity.class)
public abstract class LivingEntityCanTargetMixin {

    @Inject(method = "canTarget(Lnet/minecraft/entity/LivingEntity;)Z", at = @At("HEAD"), cancellable = true)
    private void occupiedVillages$ignoreCaptives(LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
        if (!((Object) this instanceof RaiderEntity)) {
            return;
        }

        if (target instanceof CaptiveMark mark && mark.occupiedVillages$isCaptive()) {
            cir.setReturnValue(false);
        } else if (target instanceof MerchantEntity && (Object) this instanceof GarrisonMark garrison && garrison.occupiedVillages$isGarrison()) {
            cir.setReturnValue(false);
        }
    }
}
