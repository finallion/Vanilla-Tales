package com.lion.bondedpairs.mixin;

import com.lion.bondedpairs.BondAggro;
import com.lion.bondedpairs.BondThread;
import com.lion.bondedpairs.access.BondedPairAccess;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.util.Uuids;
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

    @Inject(method = "writeCustomData", at = @At("TAIL"))
    private void bondedPairs$write(WriteView view, CallbackInfo ci) {
        if (this.bondedPairs$partner != null) {
            view.put(PARTNER_KEY, Uuids.INT_STREAM_CODEC, this.bondedPairs$partner);
        }

        if (this.bondedPairs$vengeanceUntil != 0) {
            view.putLong(VENGEANCE_KEY, this.bondedPairs$vengeanceUntil);
        }

        if (this.bondedPairs$firstKiller != null) {
            view.put(FIRST_KILLER_KEY, Uuids.INT_STREAM_CODEC, this.bondedPairs$firstKiller);
        }
    }

    @Inject(method = "readCustomData", at = @At("TAIL"))
    private void bondedPairs$read(ReadView view, CallbackInfo ci) {
        this.bondedPairs$partner = view.read(PARTNER_KEY, Uuids.INT_STREAM_CODEC).orElse(null);
        this.bondedPairs$vengeanceUntil = view.getLong(VENGEANCE_KEY, 0);
        this.bondedPairs$firstKiller = view.read(FIRST_KILLER_KEY, Uuids.INT_STREAM_CODEC).orElse(null);
    }

    @Inject(method = "setTarget", at = @At("TAIL"))
    private void bondedPairs$shareTarget(@Nullable LivingEntity target, CallbackInfo ci) {
        MobEntity self = (MobEntity) (Object) this;
        BondAggro.shareToPartner(self, self.getTarget(), bondedPairs$sharingTarget);
    }

    @Inject(method = "mobTick", at = @At("TAIL"))
    private void bondedPairs$threadTick(CallbackInfo ci) {
        BondThread.tick((MobEntity) (Object) this);
    }
}
