package com.lion.bondedpairs.mixin;

import com.lion.bondedpairs.BondLookup;
import com.lion.bondedpairs.BondThread;
import com.lion.bondedpairs.access.BondedPairAccess;
import com.lion.bondedpairs.config.BondedPairsConfig;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.TargetPredicate;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

@Mixin(MobEntity.class)
public abstract class MobEntityMixin implements BondedPairAccess {
    @Unique
    private static final String PARTNER_KEY = "bonded_pairs:partner";
    @Unique
    private static final String VENGEANCE_KEY = "bonded_pairs:vengeance_until";
    @Unique
    private static final String FIRST_KILLER_KEY = "bonded_pairs:first_killer";
    @Unique
    private static final ThreadLocal<Boolean> bondedPairs$sharingTarget = ThreadLocal.withInitial(() -> false);

    @Unique
    @Nullable
    private UUID bondedPairs$partner;
    @Unique
    private long bondedPairs$vengeanceUntil;
    @Unique
    @Nullable
    private UUID bondedPairs$firstKiller;

    @Nullable
    @Override
    public UUID bondedPairs$getPartner() {
        return this.bondedPairs$partner;
    }

    @Override
    public void bondedPairs$setPartner(@Nullable UUID partner) {
        this.bondedPairs$partner = partner;
    }

    @Override
    public long bondedPairs$getVengeanceUntil() {
        return this.bondedPairs$vengeanceUntil;
    }

    @Override
    public void bondedPairs$setVengeanceUntil(long tick) {
        this.bondedPairs$vengeanceUntil = tick;
    }

    @Nullable
    @Override
    public UUID bondedPairs$getFirstKiller() {
        return this.bondedPairs$firstKiller;
    }

    @Override
    public void bondedPairs$setFirstKiller(@Nullable UUID killer) {
        this.bondedPairs$firstKiller = killer;
    }

    @Inject(method = "writeCustomDataToNbt", at = @At("TAIL"))
    private void bondedPairs$write(NbtCompound nbt, CallbackInfo ci) {
        if (this.bondedPairs$partner != null) nbt.putUuid(PARTNER_KEY, this.bondedPairs$partner);
        if (this.bondedPairs$vengeanceUntil != 0) nbt.putLong(VENGEANCE_KEY, this.bondedPairs$vengeanceUntil);
        if (this.bondedPairs$firstKiller != null) nbt.putUuid(FIRST_KILLER_KEY, this.bondedPairs$firstKiller);
    }

    @Inject(method = "readCustomDataFromNbt", at = @At("TAIL"))
    private void bondedPairs$read(NbtCompound nbt, CallbackInfo ci) {
        this.bondedPairs$partner = nbt.containsUuid(PARTNER_KEY) ? nbt.getUuid(PARTNER_KEY) : null;
        this.bondedPairs$vengeanceUntil = nbt.contains(VENGEANCE_KEY) ? nbt.getLong(VENGEANCE_KEY) : 0;
        this.bondedPairs$firstKiller = nbt.containsUuid(FIRST_KILLER_KEY) ? nbt.getUuid(FIRST_KILLER_KEY) : null;
    }

    @Inject(method = "setTarget", at = @At("TAIL"))
    private void bondedPairs$shareTarget(@Nullable LivingEntity target, CallbackInfo ci) {
        if (bondedPairs$sharingTarget.get()) return;
        MobEntity self = (MobEntity) (Object) this;
        LivingEntity actual = self.getTarget();
        if (actual == null || actual == self) return;
        MobEntity partner = BondLookup.partner(self);
        if (partner == null || actual == partner || partner.getTarget() != null) return;
        if (!TargetPredicate.createAttackable().ignoreVisibility().test(partner, actual)) return;
        bondedPairs$sharingTarget.set(true);
        try {
            partner.setTarget(actual);
        } finally {
            bondedPairs$sharingTarget.set(false);
        }
    }

    @Inject(method = "mobTick", at = @At("TAIL"))
    private void bondedPairs$threadTick(CallbackInfo ci) {
        MobEntity self = (MobEntity) (Object) this;
        if (self.getWorld().isClient || !BondedPairsConfig.get().threadParticles) return;
        if (self.age % 10 != 0 || !(self.getWorld() instanceof ServerWorld serverWorld)) return;
        MobEntity partner = BondLookup.partner(self);
        if (partner == null || self.getUuid().compareTo(partner.getUuid()) >= 0) return;
        if (self.distanceTo(partner) > 16.0) return;
        double midX = (self.getX() + partner.getX()) / 2.0;
        double midY = (self.getY() + partner.getY()) / 2.0;
        double midZ = (self.getZ() + partner.getZ()) / 2.0;
        if (!serverWorld.isPlayerInRange(midX, midY, midZ, 32.0)) return;
        BondThread.draw(serverWorld, self, partner);
    }
}
