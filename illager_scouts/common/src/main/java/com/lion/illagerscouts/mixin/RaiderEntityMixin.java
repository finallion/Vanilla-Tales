package com.lion.illagerscouts.mixin;

import com.lion.illagerscouts.access.ScoutData;
import net.minecraft.world.entity.monster.illager.Pillager;
import net.minecraft.world.entity.raid.Raider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Raider.class)
public abstract class RaiderEntityMixin {
    @Inject(method = "canJoinPatrol", at = @At("HEAD"), cancellable = true)
    private void illagerScouts$excludeScoutFromPatrols(CallbackInfoReturnable<Boolean> cir) {
        Raider self = (Raider) (Object) this;

        if (self instanceof Pillager pillager && ((ScoutData) pillager).illagerScouts$getBell() != null) {
            cir.setReturnValue(false);
        }
    }
}
