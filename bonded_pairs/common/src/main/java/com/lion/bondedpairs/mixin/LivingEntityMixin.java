package com.lion.bondedpairs.mixin;

import com.lion.bondedpairs.BondAggro;
import com.lion.bondedpairs.BondDamageShare;
import com.lion.bondedpairs.BondLookup;
import com.lion.bondedpairs.BondLoot;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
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
    private Mob bondedPairs$pendingPartner;
    @Unique
    private float bondedPairs$pendingShare;

    @Shadow
    protected abstract void dropFromLootTable(ServerLevel world, DamageSource damageSource, boolean causedByPlayer);

    @Inject(method = "hurtServer", at = @At("HEAD"))
    private void bondedPairs$notePartnerShare(ServerLevel world, DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        bondedPairs$pendingPartner = null;
        bondedPairs$pendingShare = 0F;
        LivingEntity self = (LivingEntity) (Object) this;

        if (!(self instanceof Mob mob)) {
            return;
        }

        BondDamageShare.Pending pending = BondDamageShare.note(mob, source, amount, bondedPairs$sharingDamage);

        if (pending == null) {
            return;
        }

        bondedPairs$pendingPartner = pending.partner();
        bondedPairs$pendingShare = pending.share();
    }

    @Inject(method = "hurtServer", at = @At("RETURN"))
    private void bondedPairs$applyPartnerShare(ServerLevel world, DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        Mob partner = bondedPairs$pendingPartner;
        float share = bondedPairs$pendingShare;
        bondedPairs$pendingPartner = null;
        bondedPairs$pendingShare = 0F;
        BondDamageShare.apply(partner, share, cir.getReturnValueZ(), world, source, bondedPairs$sharingDamage);
    }

    @Inject(method = "setLastHurtByMob", at = @At("TAIL"))
    private void bondedPairs$shareAttackerAsTarget(@Nullable LivingEntity attacker, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;

        if (self instanceof Mob mob) {
            BondAggro.shareToPartner(mob, self.getLastHurtByMob(), bondedPairs$sharingAttacker);
        }
    }

    @Inject(method = "applyItemBlocking", at = @At("HEAD"), cancellable = true)
    private void bondedPairs$ignoreShieldDuringVengeance(ServerLevel world, DamageSource source, float amount, CallbackInfoReturnable<Float> cir) {
        if (source.getEntity() instanceof Mob mob && BondLookup.inVengeance(mob)) {
            cir.setReturnValue(0.0F);
        }
    }

    @Inject(method = "dropFromLootTable", at = @At("TAIL"))
    private void bondedPairs$doubleLoot(ServerLevel world, DamageSource damageSource, boolean causedByPlayer, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;

        if (self instanceof Mob mob) {
            BondLoot.maybeDoubleLoot(
                    mob,
                    damageSource,
                    bondedPairs$droppingExtraLoot,
                    () -> this.dropFromLootTable(world, damageSource, causedByPlayer)
            );
        }
    }
}
