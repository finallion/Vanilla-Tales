package com.lion.raidaftermath.mixin;

import com.lion.raidaftermath.recording.DamageRecorder;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.decoration.EndCrystalEntity;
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

    @Inject(method = "affectWorld", at = @At("HEAD"))
    private void raidaftermath$recordBeforeDestroy(boolean particles, CallbackInfo ci) {
        Explosion self = (Explosion) (Object) this;
        if (!self.shouldDestroy() || !(this.world instanceof ServerWorld serverWorld)) return;
        if (self.getCausingEntity() instanceof PlayerEntity) return;
        if (self.getEntity() instanceof EndCrystalEntity) return;
        if (self.getDamageSource().isOf(DamageTypes.BAD_RESPAWN_POINT)) return;
        DamageRecorder.recordExplosion(serverWorld, self.getAffectedBlocks());
    }
}
