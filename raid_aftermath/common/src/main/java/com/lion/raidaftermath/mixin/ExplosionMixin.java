package com.lion.raidaftermath.mixin;

import com.lion.raidaftermath.recording.DamageRecorder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.minecart.MinecartTNT;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ServerExplosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(ServerExplosion.class)
public abstract class ExplosionMixin {
    /// Records only mob blasts and only blocks of the blast_rebuildable tag. TNT blasts record nothing.
    @Inject(method = "interactWithBlocks", at = @At("HEAD"))
    private void raidaftermath$recordBeforeDestroy(List<BlockPos> positions, CallbackInfo ci) {
        Explosion self = (Explosion) (Object) this;
        Entity source = self.getDirectSourceEntity();

        if (source instanceof PrimedTnt || source instanceof MinecartTNT) {
            return;
        }

        LivingEntity causingEntity = self.getIndirectSourceEntity();

        if (causingEntity != null && !(causingEntity instanceof Player)) {
            DamageRecorder.recordExplosion(self.level(), positions);
        }
    }
}
