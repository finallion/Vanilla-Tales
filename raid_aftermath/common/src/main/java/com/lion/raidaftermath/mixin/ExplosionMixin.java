package com.lion.raidaftermath.mixin;

import com.lion.raidaftermath.recording.DamageRecorder;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.explosion.Explosion;
import net.minecraft.world.explosion.ExplosionImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(ExplosionImpl.class)
public abstract class ExplosionMixin {
    /// A hostile mob or a mob-lit TNT igniter, never a player or an unignited placement.
    @Inject(method = "destroyBlocks", at = @At("HEAD"))
    private void raidaftermath$recordBeforeDestroy(List<BlockPos> positions, CallbackInfo ci) {
        Explosion self = (Explosion) (Object) this;
        LivingEntity causingEntity = self.getCausingEntity();
        if (causingEntity != null && !(causingEntity instanceof PlayerEntity)) {
            DamageRecorder.recordExplosion(self.getWorld(), positions);
        }
    }
}
