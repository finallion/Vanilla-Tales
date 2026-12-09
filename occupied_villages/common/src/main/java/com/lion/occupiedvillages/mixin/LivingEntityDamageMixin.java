package com.lion.occupiedvillages.mixin;

import com.lion.occupiedvillages.access.CaptiveMark;
import com.lion.occupiedvillages.access.GarrisonMark;
import com.lion.occupiedvillages.village.GarrisonCredit;
import com.lion.occupiedvillages.village.VillageState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.raid.Raider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/// Tracks which players fought a garrison, so liberation knows who earns the reward.
@Mixin(LivingEntity.class)
public abstract class LivingEntityDamageMixin {

    /// Arrows, fangs and the ravager roar aimed at a player never hurt a captive standing close by.
    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void occupiedVillages$shieldCaptive(ServerLevel world, DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (!(((Object) this) instanceof CaptiveMark captive) || !captive.occupiedVillages$isCaptive()) {
            return;
        }

        Entity attacker = source.getEntity();
        boolean fromGarrison = attacker instanceof Vex
            || attacker instanceof GarrisonMark mark && mark.occupiedVillages$isGarrison();

        if (fromGarrison) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "hurtServer", at = @At("RETURN"))
    private void occupiedVillages$trackContributor(ServerLevel world, DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() || amount <= 0.0f) {
            return;
        }

        if (!(((Object) this) instanceof Raider raider) || raider.level().isClientSide()) {
            return;
        }

        GarrisonMark mark = (GarrisonMark) raider;

        if (!mark.occupiedVillages$isGarrison()) {
            return;
        }

        ServerPlayer player = GarrisonCredit.resolve(raider, source);

        if (player != null) {
            VillageState.get((ServerLevel) raider.level()).addContributor(mark.occupiedVillages$getGarrisonVillage(), player.getUUID());
        }
    }
}
