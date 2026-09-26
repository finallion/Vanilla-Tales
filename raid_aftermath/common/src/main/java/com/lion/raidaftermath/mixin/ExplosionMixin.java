package com.lion.raidaftermath.mixin;

import com.lion.raidaftermath.recording.DamageRecorder;
import com.lion.raidaftermath.recording.DropSuppression;
import com.mojang.datafixers.util.Pair;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.explosion.Explosion;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Explosion.class)
public abstract class ExplosionMixin {
    @Shadow @Final private World world;

    /// A hostile mob or a mob-lit TNT igniter, never a player or an unignited placement.
    @Inject(method = "affectWorld", at = @At("HEAD"))
    private void raidaftermath$recordBeforeDestroy(boolean particles, CallbackInfo ci) {
        if (!(this.world instanceof ServerWorld serverWorld)) return;
        DropSuppression.begin(serverWorld);
        Explosion self = (Explosion) (Object) this;
        if (self.shouldDestroy()) {
            LivingEntity causingEntity = self.getCausingEntity();
            if (causingEntity != null && !(causingEntity instanceof PlayerEntity)) {
                DropSuppression.addAll(DamageRecorder.recordExplosion(serverWorld, self.getAffectedBlocks()));
            }
        }
    }

    @Inject(method = "affectWorld", at = @At("RETURN"))
    private void raidaftermath$clearRecordedPositions(boolean particles, CallbackInfo ci) {
        DropSuppression.end();
    }

    /// Skips merging a recorded position's drop into the pending stack list so it never reaches dropStack.
    @Inject(method = "tryMergeStack", at = @At("HEAD"), cancellable = true, require = 0)
    private static void raidaftermath$suppressRecordedDrop(ObjectArrayList<Pair<ItemStack, BlockPos>> stacks, ItemStack stack, BlockPos pos, CallbackInfo ci) {
        if (DropSuppression.isSuppressed(pos)) ci.cancel();
    }
}
