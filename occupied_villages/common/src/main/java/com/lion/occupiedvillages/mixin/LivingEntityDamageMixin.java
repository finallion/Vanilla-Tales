package com.lion.occupiedvillages.mixin;

import com.lion.occupiedvillages.access.CaptiveMark;
import com.lion.occupiedvillages.access.GarrisonMark;
import com.lion.occupiedvillages.village.GarrisonCredit;
import com.lion.occupiedvillages.village.VillageState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.VexEntity;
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

    /// Arrows, fangs and the ravager roar aimed at a player never hurt a captive standing close by.
    @Inject(method = "damage", at = @At("HEAD"), cancellable = true)
    private void occupiedVillages$shieldCaptive(ServerWorld world, DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (!(((Object) this) instanceof CaptiveMark captive) || !captive.occupiedVillages$isCaptive()) {
            return;
        }

        Entity attacker = source.getAttacker();
        boolean fromGarrison = attacker instanceof VexEntity
            || attacker instanceof GarrisonMark mark && mark.occupiedVillages$isGarrison();

        if (fromGarrison) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "damage", at = @At("RETURN"))
    private void occupiedVillages$trackContributor(ServerWorld world, DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() || amount <= 0.0f) {
            return;
        }

        if (!(((Object) this) instanceof RaiderEntity raider) || raider.getEntityWorld().isClient()) {
            return;
        }

        GarrisonMark mark = (GarrisonMark) raider;

        if (!mark.occupiedVillages$isGarrison()) {
            return;
        }

        ServerPlayerEntity player = GarrisonCredit.resolve(raider, source);

        if (player != null) {
            VillageState.get((ServerWorld) raider.getEntityWorld()).addContributor(mark.occupiedVillages$getGarrisonVillage(), player.getUuid());
        }
    }
}
