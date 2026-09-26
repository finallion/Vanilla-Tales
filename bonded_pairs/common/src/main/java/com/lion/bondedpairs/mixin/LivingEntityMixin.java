package com.lion.bondedpairs.mixin;

import com.lion.bondedpairs.BondLookup;
import com.lion.bondedpairs.BondedPairsAdvancements;
import com.lion.bondedpairs.access.BondedPairAccess;
import com.lion.bondedpairs.config.BondedPairsConfig;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.TargetPredicate;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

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
    private float bondedPairs$pendingShare;

    @Shadow
    protected abstract void dropLoot(DamageSource damageSource, boolean causedByPlayer);

    @Inject(method = "damage", at = @At("HEAD"))
    private void bondedPairs$notePartnerShare(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        bondedPairs$pendingPartner = null;
        bondedPairs$pendingShare = 0F;
        if (bondedPairs$sharingDamage.get()) return;
        if (source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        if (source.getAttacker() == null && source.getSource() == null) return;
        LivingEntity self = (LivingEntity) (Object) this;
        if (!(self instanceof MobEntity mob)) return;
        MobEntity partner = BondLookup.partner(mob);
        if (partner == null) return;
        bondedPairs$pendingPartner = partner;
        bondedPairs$pendingShare = amount * (float) BondedPairsConfig.get().partnerShare;
    }

    @Inject(method = "damage", at = @At("RETURN"))
    private void bondedPairs$applyPartnerShare(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        MobEntity partner = bondedPairs$pendingPartner;
        float share = bondedPairs$pendingShare;
        bondedPairs$pendingPartner = null;
        bondedPairs$pendingShare = 0F;
        if (partner == null || !cir.getReturnValueZ()) return;
        bondedPairs$sharingDamage.set(true);
        int partnerCooldown = partner.timeUntilRegen;
        // The share is not a separate hit, so the partner's damage cooldown must neither absorb nor extend it.
        partner.timeUntilRegen = 0;
        try {
            partner.damage(source, share);
        } finally {
            partner.timeUntilRegen = partnerCooldown;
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
        bondedPairs$grantKillAdvancements(mob, partner, damageSource, serverWorld);
        ((BondedPairAccess) mob).bondedPairs$setPartner(null);
        if (partner == null) return;
        ((BondedPairAccess) partner).bondedPairs$setPartner(null);
        int seconds = BondedPairsConfig.get().vengeanceSeconds;
        partner.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, seconds * 20, 1));
        ((BondedPairAccess) partner).bondedPairs$setVengeanceUntil(serverWorld.getTime() + (long) seconds * 20L);
    }

    /// The second death of a pair relies on the survivor's own record, not on the partner link.
    @Unique
    private void bondedPairs$grantKillAdvancements(MobEntity mob, @Nullable MobEntity partner, DamageSource damageSource, ServerWorld world) {
        Entity attacker = damageSource.getAttacker();
        UUID partnerId = ((BondedPairAccess) mob).bondedPairs$getPartner();
        // An exploding creeper is already dead, so the alive-partner lookup misses it.
        if (attacker instanceof MobEntity killerPartner && attacker.getUuid().equals(partnerId)) {
            bondedPairs$grantFriendlyFire(killerPartner, world);
        }
        if (partner != null) {
            if (attacker instanceof ServerPlayerEntity killer) {
                ((BondedPairAccess) partner).bondedPairs$setFirstKiller(killer.getUuid());
            }
        }
        if (!(attacker instanceof ServerPlayerEntity killer)) return;
        UUID firstKiller = ((BondedPairAccess) mob).bondedPairs$getFirstKiller();
        if (firstKiller == null || !firstKiller.equals(killer.getUuid())) return;
        BondedPairsAdvancements.grant(killer, "heartbreaker");
        long until = ((BondedPairAccess) mob).bondedPairs$getVengeanceUntil();
        long start = until - (long) BondedPairsConfig.get().vengeanceSeconds * 20L;
        if (until > 0 && world.getTime() == start) {
            BondedPairsAdvancements.grant(killer, "two_birds");
        }
    }

    @Unique
    private void bondedPairs$grantFriendlyFire(MobEntity killerPartner, ServerWorld world) {
        LivingEntity target = killerPartner.getTarget();
        if (target instanceof ServerPlayerEntity player) {
            BondedPairsAdvancements.grant(player, "friendly_fire");
            return;
        }
        for (ServerPlayerEntity player : world.getPlayers(p -> !p.isSpectator() && p.squaredDistanceTo(killerPartner) <= 256.0)) {
            BondedPairsAdvancements.grant(player, "friendly_fire");
        }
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
        if (damageSource.getAttacker() instanceof ServerPlayerEntity killer) {
            BondedPairsAdvancements.grant(killer, "cold_revenge");
        }
        bondedPairs$droppingExtraLoot.set(true);
        try {
            this.dropLoot(damageSource, causedByPlayer);
        } finally {
            bondedPairs$droppingExtraLoot.set(false);
        }
    }
}
