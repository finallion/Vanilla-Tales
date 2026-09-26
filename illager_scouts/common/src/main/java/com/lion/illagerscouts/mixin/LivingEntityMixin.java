package com.lion.illagerscouts.mixin;

import com.lion.illagerscouts.access.ScoutData;
import com.lion.illagerscouts.village.ForecastService;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.PillagerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// A dying scout cancels its forecast and the patrol it watches for.
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

    @Inject(method = "onDeath", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/entity/damage/DamageTracker;update()V",
            shift = At.Shift.AFTER))
    private void illagerScouts$onScoutDeath(DamageSource damageSource, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!(self instanceof PillagerEntity scout) || ((ScoutData) scout).illagerScouts$getBell() == null) {
            return;
        }
        if (!(self.getWorld() instanceof ServerWorld world)) {
            return;
        }
        Entity attacker = damageSource.getAttacker();
        ServerPlayerEntity killer = attacker instanceof ServerPlayerEntity player && !player.isSpectator() ? player : null;
        ForecastService.handleScoutDeath(world, scout, killer);
    }
}
