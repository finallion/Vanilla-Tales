package com.lion.newtenants.mixin;

import com.lion.newtenants.config.NewTenantsConfig;
import com.lion.newtenants.site.SiteState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.level.NaturalSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NaturalSpawner.class)
public abstract class SpawnHelperMixin {
    @Inject(
            method = "isValidPositionForMob(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Mob;D)Z",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void newTenants$blockWitches(
            ServerLevel world,
            Mob entity,
            double squaredDistance,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (!(entity instanceof Witch) || !NewTenantsConfig.get().enabled) {
            return;
        }

        if (SiteState.get(world).keepsWitchesOut(world, entity.blockPosition())) {
            cir.setReturnValue(false);
        }
    }
}
