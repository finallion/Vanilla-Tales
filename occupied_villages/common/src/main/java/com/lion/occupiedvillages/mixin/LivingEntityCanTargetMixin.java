package com.lion.occupiedvillages.mixin;

import com.lion.occupiedvillages.access.CaptiveMark;
import com.lion.occupiedvillages.access.GarrisonMark;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.raid.Raider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/// Illagers never pick a captive as a target, and a garrison member never picks any villager or trader.
@Mixin(LivingEntity.class)
public abstract class LivingEntityCanTargetMixin {

    @Inject(method = "canAttack(Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("HEAD"), cancellable = true)
    private void occupiedVillages$ignoreCaptives(LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
        if (!((Object) this instanceof Raider)) {
            return;
        }

        if (target instanceof CaptiveMark mark && mark.occupiedVillages$isCaptive()) {
            cir.setReturnValue(false);
        } else if (target instanceof AbstractVillager && (Object) this instanceof GarrisonMark garrison && garrison.occupiedVillages$isGarrison()) {
            cir.setReturnValue(false);
        }
    }
}
