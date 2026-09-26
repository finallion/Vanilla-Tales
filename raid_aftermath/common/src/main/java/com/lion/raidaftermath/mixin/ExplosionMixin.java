package com.lion.raidaftermath.mixin;

import com.lion.raidaftermath.recording.DamageRecorder;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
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
        Explosion self = (Explosion) (Object) this;
        if (!self.shouldDestroy()) return;
        LivingEntity causingEntity = self.getCausingEntity();
        if (causingEntity != null && !(causingEntity instanceof PlayerEntity)) {
            DamageRecorder.recordExplosion(serverWorld, self.getAffectedBlocks());
        }
    }
}
