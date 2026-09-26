package com.lion.raidaftermath.mixin;

import com.lion.raidaftermath.recording.DropSuppression;
import net.minecraft.block.AbstractBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// Suppresses the XP orb for a recorded position, the same guard as BlockMixin's item drop.
@Mixin(AbstractBlock.AbstractBlockState.class)
public abstract class AbstractBlockStateMixin {
    @Inject(method = "onStacksDropped", at = @At("HEAD"), cancellable = true)
    private void raidaftermath$suppressRecordedXp(ServerWorld world, BlockPos pos, ItemStack tool, boolean dropExperience, CallbackInfo ci) {
        if (DropSuppression.isSuppressed(world, pos)) ci.cancel();
    }
}
