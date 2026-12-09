package com.lion.bondedpairs.mixin;

import com.lion.bondedpairs.BondAggro;
import com.lion.bondedpairs.BondDamageShare;
import com.lion.bondedpairs.BondLookup;
import com.lion.bondedpairs.BondLoot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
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
    private float bondedPairs$pendingShare;

    @Shadow
    protected abstract void dropLoot(DamageSource damageSource, boolean causedByPlayer);

    @Inject(method = "damage", at = @At("HEAD"))
    private void bondedPairs$notePartnerShare(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        bondedPairs$pendingPartner = null;
        bondedPairs$pendingShare = 0F;
        LivingEntity self = (LivingEntity) (Object) this;

        if (!(self instanceof MobEntity mob)) {
            return;
        }

        BondDamageShare.Pending pending = BondDamageShare.note(mob, source, amount, bondedPairs$sharingDamage);

        if (pending == null) {
            return;
        }

        bondedPairs$pendingPartner = pending.partner();
        bondedPairs$pendingShare = pending.share();
    }

    @Inject(method = "damage", at = @At("RETURN"))
    private void bondedPairs$applyPartnerShare(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        MobEntity partner = bondedPairs$pendingPartner;
        float share = bondedPairs$pendingShare;
        bondedPairs$pendingPartner = null;
        bondedPairs$pendingShare = 0F;
        BondDamageShare.apply(partner, share, cir.getReturnValueZ(), source, bondedPairs$sharingDamage);
    }

    @Inject(method = "setAttacker", at = @At("TAIL"))
    private void bondedPairs$shareAttackerAsTarget(@Nullable LivingEntity attacker, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;

        if (self instanceof MobEntity mob) {
            BondAggro.shareToPartner(mob, self.getAttacker(), bondedPairs$sharingAttacker);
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

        if (self instanceof MobEntity mob) {
            BondLoot.maybeDoubleLoot(
                    mob,
                    damageSource,
                    bondedPairs$droppingExtraLoot,
                    () -> this.dropLoot(damageSource, causedByPlayer)
            );
        }
    }
}
