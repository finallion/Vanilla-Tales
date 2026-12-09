package com.lion.newtenants.mixin;

import com.lion.newtenants.config.NewTenantsConfig;
import com.lion.newtenants.site.SiteState;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.WitchEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.SpawnHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SpawnHelper.class)
public abstract class SpawnHelperMixin {
    @Inject(
            method = "isValidSpawn(Lnet/minecraft/server/world/ServerWorld;Lnet/minecraft/entity/mob/MobEntity;D)Z",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void newTenants$blockWitches(
            ServerWorld world,
            MobEntity entity,
            double squaredDistance,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (!(entity instanceof WitchEntity) || !NewTenantsConfig.get().enabled) {
            return;
        }

        if (SiteState.get(world).keepsWitchesOut(world, entity.getBlockPos())) {
            cir.setReturnValue(false);
        }
    }
}
