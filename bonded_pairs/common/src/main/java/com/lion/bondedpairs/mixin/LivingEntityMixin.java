package com.lion.bondedpairs.mixin;

import com.lion.bondedpairs.BondLookup;
import com.lion.bondedpairs.access.BondedPairAccess;
import com.lion.bondedpairs.config.BondedPairsConfig;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.TargetPredicate;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.world.ServerWorld;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Unique
    private static final ThreadLocal<Boolean> bondedPairs$sharingDamage = ThreadLocal.withInitial(() -> false);
    @Unique
    private static final ThreadLocal<Boolean> bondedPairs$sharingAttacker = ThreadLocal.withInitial(() -> false);
    @Unique
    private static final ThreadLocal<Boolean> bondedPairs$droppingExtraLoot = ThreadLocal.withInitial(() -> false);
    @Unique
    @Nullable
    private MobEntity bondedPairs$pendingPartner;
    @Unique
    private float bondedPairs$pendingHalf;

    @Shadow
    protected abstract void dropLoot(DamageSource damageSource, boolean causedByPlayer);

    @ModifyVariable(method = "damage", at = @At("HEAD"), argsOnly = true)
    private float bondedPairs$halveDamage(float amount, DamageSource source) {
        bondedPairs$pendingPartner = null;
        bondedPairs$pendingHalf = 0F;
        if (bondedPairs$sharingDamage.get()) return amount;
        if (source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) return amount;
        if (source.getAttacker() == null && source.getSource() == null) return amount;
        LivingEntity self = (LivingEntity) (Object) this;
        if (!(self instanceof MobEntity mob)) return amount;
        MobEntity partner = BondLookup.partner(mob);
        if (partner == null) return amount;
        float half = amount / 2.0F;
        bondedPairs$pendingPartner = partner;
        bondedPairs$pendingHalf = half;
        return half;
    }

    @Inject(method = "damage", at = @At("RETURN"))
    private void bondedPairs$applyPendingHalf(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        MobEntity partner = bondedPairs$pendingPartner;
        float half = bondedPairs$pendingHalf;
        bondedPairs$pendingPartner = null;
        bondedPairs$pendingHalf = 0F;
        if (partner == null || !cir.getReturnValueZ()) return;
        bondedPairs$sharingDamage.set(true);
        try {
            partner.damage(source, half);
        } finally {
            bondedPairs$sharingDamage.set(false);
        }
    }

    @Inject(method = "setAttacker", at = @At("TAIL"))
    private void bondedPairs$shareAttackerAsTarget(@Nullable LivingEntity attacker, CallbackInfo ci) {
        if (bondedPairs$sharingAttacker.get()) return;
        LivingEntity self = (LivingEntity) (Object) this;
        if (!(self instanceof MobEntity mob)) return;
        LivingEntity actual = self.getAttacker();
        if (actual == null || actual == self) return;
        MobEntity partner = BondLookup.partner(mob);
        if (partner == null || actual == partner || partner.getTarget() != null) return;
        if (!TargetPredicate.createAttackable().ignoreVisibility().test(partner, actual)) return;
        bondedPairs$sharingAttacker.set(true);
        try {
            partner.setTarget(actual);
        } finally {
            bondedPairs$sharingAttacker.set(false);
        }
    }

    @Inject(method = "onDeath", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/damage/DamageTracker;update()V"))
    private void bondedPairs$vengeance(DamageSource damageSource, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!(self instanceof MobEntity mob) || !(mob.getWorld() instanceof ServerWorld serverWorld)) return;
        MobEntity partner = BondLookup.partner(mob);
        ((BondedPairAccess) mob).bondedPairs$setPartner(null);
        if (partner == null) return;
        ((BondedPairAccess) partner).bondedPairs$setPartner(null);
        int seconds = BondedPairsConfig.get().vengeanceSeconds;
        partner.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, seconds * 20, 1));
        ((BondedPairAccess) partner).bondedPairs$setVengeanceUntil(serverWorld.getTime() + (long) seconds * 20L);
    }

    @Inject(method = "blockedByShield", at = @At("HEAD"), cancellable = true)
    private void bondedPairs$ignoreShieldDuringVengeance(DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        if (source.getAttacker() instanceof MobEntity mob && BondLookup.inVengeance(mob)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "dropLoot", at = @At("TAIL"))
    private void bondedPairs$doubleLoot(DamageSource damageSource, boolean causedByPlayer, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (bondedPairs$droppingExtraLoot.get() || !(self instanceof MobEntity mob) || !BondLookup.canDoubleLoot(mob)) return;
        bondedPairs$droppingExtraLoot.set(true);
        try {
            this.dropLoot(damageSource, causedByPlayer);
        } finally {
            bondedPairs$droppingExtraLoot.set(false);
        }
    }
}
