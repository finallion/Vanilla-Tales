package com.lion.occupiedvillages.mixin;

import com.lion.occupiedvillages.access.CaptiveMark;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// A captive villager never calls an iron golem to fight its own garrison.
@Mixin(VillagerEntity.class)
public abstract class VillagerEntitySummonGolemMixin {

    @Inject(method = "summonGolem", at = @At("HEAD"), cancellable = true)
    private void occupiedVillages$blockCaptiveSummon(ServerWorld world, long time, int requiredCount, CallbackInfo ci) {
        if (((CaptiveMark) this).occupiedVillages$isCaptive()) {
            ci.cancel();
        }
    }
}
