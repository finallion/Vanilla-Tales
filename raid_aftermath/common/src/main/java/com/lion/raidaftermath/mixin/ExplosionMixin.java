package com.lion.raidaftermath.mixin;

import com.lion.raidaftermath.recording.DamageRecorder;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.vehicle.TntMinecartEntity;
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
    /// Records only mob blasts and only blocks of the blast_rebuildable tag. TNT blasts record nothing.
    @Inject(method = "destroyBlocks", at = @At("HEAD"))
    private void raidaftermath$recordBeforeDestroy(List<BlockPos> positions, CallbackInfo ci) {
        Explosion self = (Explosion) (Object) this;
        Entity source = self.getEntity();

        if (source instanceof TntEntity || source instanceof TntMinecartEntity) {
            return;
        }

        LivingEntity causingEntity = self.getCausingEntity();

        if (causingEntity != null && !(causingEntity instanceof PlayerEntity)) {
            DamageRecorder.recordExplosion(self.getWorld(), positions);
        }
    }
}
