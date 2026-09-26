package com.lion.occupiedvillages.mixin;

import com.lion.occupiedvillages.config.OccupiedVillagesConfig;
import com.lion.occupiedvillages.village.VillageState;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// Heals a nearby occupied village's garrison to full health when a player dies.
@Mixin(ServerPlayerEntity.class)
public abstract class ServerPlayerEntityDeathMixin {

    @Inject(method = "onDeath", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/damage/DamageTracker;update()V"))
    private void occupiedVillages$healGarrison(DamageSource damageSource, CallbackInfo ci) {
        ServerPlayerEntity self = (ServerPlayerEntity) (Object) this;
        ServerWorld world = self.getServerWorld();
        VillageState.get(world).healGarrisonNear(world, self.getBlockPos(), OccupiedVillagesConfig.get().activationRange);
    }
}
