package com.lion.occupiedvillages.mixin;

import com.lion.occupiedvillages.access.CaptiveMark;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// A captive villager never calls an iron golem to fight its own garrison.
@Mixin(Villager.class)
public abstract class VillagerEntitySummonGolemMixin {

    @Inject(method = "spawnGolemIfNeeded", at = @At("HEAD"), cancellable = true)
    private void occupiedVillages$blockCaptiveSummon(ServerLevel world, long time, int requiredCount, CallbackInfo ci) {
        if (((CaptiveMark) this).occupiedVillages$isCaptive()) {
            ci.cancel();
        }
    }
}
