package com.lion.occupiedvillages.mixin;

import com.lion.occupiedvillages.access.CaptiveMark;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/// A captive villager is held, not for trade.
@Mixin(VillagerEntity.class)
public abstract class VillagerEntityInteractMixin {

    @Inject(method = "interactMob", at = @At("HEAD"), cancellable = true)
    private void occupiedVillages$blockCaptiveTrade(PlayerEntity player, Hand hand, CallbackInfoReturnable<ActionResult> cir) {
        VillagerEntity self = (VillagerEntity) (Object) this;
        CaptiveMark mark = (CaptiveMark) self;
        if (self.getWorld() instanceof ServerWorld world) {
            mark.occupiedVillages$tryRelease(world);
        }
        if (mark.occupiedVillages$isCaptive()) {
            if (!self.getWorld().isClient) {
                player.sendMessage(Text.literal("This villager is held captive."), true);
            }
            cir.setReturnValue(ActionResult.FAIL);
        }
    }
}
