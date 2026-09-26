package com.lion.occupiedvillages.mixin;

import com.lion.occupiedvillages.access.GarrisonMark;
import com.lion.occupiedvillages.advancement.Advancements;
import com.lion.occupiedvillages.village.GarrisonRole;
import com.lion.occupiedvillages.village.VillageState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.raid.RaiderEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/// Tracks which players fought a garrison, so liberation knows who earns the reward.
@Mixin(LivingEntity.class)
public abstract class LivingEntityDamageMixin {

    @Inject(method = "damage", at = @At("RETURN"))
    private void occupiedVillages$trackContributor(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() || amount <= 0.0f) return;
        if (!(((Object) this) instanceof RaiderEntity raider) || raider.getWorld().isClient) return;
        GarrisonMark mark = (GarrisonMark) raider;
        if (!mark.occupiedVillages$isGarrison()) return;
        if (source.getAttacker() instanceof ServerPlayerEntity player) {
            VillageState.get((ServerWorld) raider.getWorld()).addContributor(mark.occupiedVillages$getGarrisonVillage(), player.getUuid());
        }
    }

    @Inject(method = "onDeath", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/damage/DamageTracker;update()V"))
    private void occupiedVillages$grantCaptainDown(DamageSource source, CallbackInfo ci) {
        if (!(((Object) this) instanceof RaiderEntity raider) || raider.getWorld().isClient) return;
        GarrisonMark mark = (GarrisonMark) raider;
        if (!mark.occupiedVillages$isGarrison() || mark.occupiedVillages$getRole() != GarrisonRole.LEADER) return;
        if (source.getAttacker() instanceof ServerPlayerEntity player) {
            Advancements.grant(player, "captain_down");
        }
    }
}
