package com.lion.illagerscouts.mixin;

import com.lion.illagerscouts.access.ScoutData;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PillagerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MobEntity.class)
public abstract class MobEntityMixin {

    @Inject(method = "setTarget", at = @At("HEAD"), cancellable = true)
    private void illagerScouts$blockScoutTarget(LivingEntity target, CallbackInfo ci) {
        MobEntity self = (MobEntity) (Object) this;

        if (self instanceof PillagerEntity pillager && ((ScoutData) pillager).illagerScouts$getBell() != null) {
            ci.cancel();
        }
    }

    @Inject(method = "setAttacking", at = @At("HEAD"), cancellable = true)
    private void illagerScouts$blockScoutAttacking(boolean attacking, CallbackInfo ci) {
        MobEntity self = (MobEntity) (Object) this;

        if (attacking && self instanceof PillagerEntity pillager && ((ScoutData) pillager).illagerScouts$getBell() != null) {
            ci.cancel();
        }
    }
}
