package com.lion.illagerscouts.mixin;

import com.lion.illagerscouts.access.ScoutData;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.illager.Pillager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
public abstract class MobEntityMixin {

    @Inject(method = "setTarget", at = @At("HEAD"), cancellable = true)
    private void illagerScouts$blockScoutTarget(LivingEntity target, CallbackInfo ci) {
        Mob self = (Mob) (Object) this;

        if (self instanceof Pillager pillager && ((ScoutData) pillager).illagerScouts$getBell() != null) {
            ci.cancel();
        }
    }

    @Inject(method = "setAggressive", at = @At("HEAD"), cancellable = true)
    private void illagerScouts$blockScoutAttacking(boolean attacking, CallbackInfo ci) {
        Mob self = (Mob) (Object) this;

        if (attacking && self instanceof Pillager pillager && ((ScoutData) pillager).illagerScouts$getBell() != null) {
            ci.cancel();
        }
    }
}
