package com.lion.occupiedvillages.mixin;

import com.lion.occupiedvillages.access.GarrisonMark;
import com.lion.occupiedvillages.village.VillageState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.raid.RaiderEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/// Tracks which players fought a garrison, so liberation knows who earns the reward.
@Mixin(LivingEntity.class)
public abstract class LivingEntityDamageMixin {

    @Inject(method = "damage", at = @At("HEAD"))
    private void occupiedVillages$trackContributor(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (!(((Object) this) instanceof RaiderEntity raider) || raider.getWorld().isClient) return;
        GarrisonMark mark = (GarrisonMark) raider;
        if (!mark.occupiedVillages$isGarrison()) return;
        if (source.getAttacker() instanceof ServerPlayerEntity player) {
            VillageState.get((ServerWorld) raider.getWorld()).addContributor(mark.occupiedVillages$getGarrisonVillage(), player.getUuid());
        }
    }
}
