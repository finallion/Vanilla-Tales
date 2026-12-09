package com.lion.raidaftermath.mixin;

import com.lion.raidaftermath.bell.BellRingAnnouncer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BellBlock.class)
public abstract class BellBlockMixin {
    @Inject(
        method = "onHit(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/phys/BlockHitResult;Lnet/minecraft/world/entity/player/Player;Z)Z",
        at = @At("RETURN")
    )
    private void raidaftermath$announceDamage(
            Level world,
            BlockState state,
            BlockHitResult hitResult,
            @Nullable Player player,
            boolean checkHitPos,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (!cir.getReturnValue() || !(player instanceof ServerPlayer serverPlayer) || !(world instanceof ServerLevel serverWorld)) {
            return;
        }

        BellRingAnnouncer.onPlayerRing(serverWorld, serverPlayer, hitResult.getBlockPos());
    }
}
