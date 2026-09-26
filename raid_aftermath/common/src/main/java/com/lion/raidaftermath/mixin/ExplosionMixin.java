package com.lion.raidaftermath.mixin;

import com.lion.raidaftermath.recording.DamageRecorder;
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
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Set;

@Mixin(Explosion.class)
public abstract class ExplosionMixin {
    @Shadow @Final private World world;

    /// Explosions run on the server thread and affectWorld never nests, so one slot per thread is enough.
    @Unique
    private static final ThreadLocal<Set<Long>> raidaftermath$recordedPositions = new ThreadLocal<>();

    /// A hostile mob or a mob-lit TNT igniter, never a player or an unignited placement.
    @Inject(method = "affectWorld", at = @At("HEAD"))
    private void raidaftermath$recordBeforeDestroy(boolean particles, CallbackInfo ci) {
        Explosion self = (Explosion) (Object) this;
        Set<Long> recorded = Set.of();
        if (self.shouldDestroy() && this.world instanceof ServerWorld serverWorld) {
            LivingEntity causingEntity = self.getCausingEntity();
            if (causingEntity != null && !(causingEntity instanceof PlayerEntity)) {
                recorded = DamageRecorder.recordExplosion(serverWorld, self.getAffectedBlocks());
            }
        }
        raidaftermath$recordedPositions.set(recorded);
    }

    @Inject(method = "affectWorld", at = @At("RETURN"))
    private void raidaftermath$clearRecordedPositions(boolean particles, CallbackInfo ci) {
        raidaftermath$recordedPositions.remove();
    }

    /// Skips merging a recorded position's drop into the pending stack list so it never reaches dropStack.
    @Inject(method = "tryMergeStack", at = @At("HEAD"), cancellable = true, require = 0)
    private static void raidaftermath$suppressRecordedDrop(ObjectArrayList<Pair<ItemStack, BlockPos>> stacks, ItemStack stack, BlockPos pos, CallbackInfo ci) {
        Set<Long> recorded = raidaftermath$recordedPositions.get();
        if (recorded != null && recorded.contains(pos.asLong())) ci.cancel();
    }
}
