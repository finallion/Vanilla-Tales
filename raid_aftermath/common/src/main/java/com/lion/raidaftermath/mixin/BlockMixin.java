package com.lion.raidaftermath.mixin;

import com.lion.raidaftermath.recording.DropSuppression;
import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// Neighbour updates during a blast break attached blocks through World.breakBlock, off the
/// explosion's own drop list. This closes that gap for every recorded position.
@Mixin(Block.class)
public abstract class BlockMixin {
    @Inject(method = "dropStack(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/item/ItemStack;)V",
        at = @At("HEAD"), cancellable = true)
    private static void raidaftermath$suppressRecordedDrop(World world, BlockPos pos, ItemStack stack, CallbackInfo ci) {
        if (world instanceof ServerWorld serverWorld && DropSuppression.isSuppressed(serverWorld, pos)) ci.cancel();
    }
}
