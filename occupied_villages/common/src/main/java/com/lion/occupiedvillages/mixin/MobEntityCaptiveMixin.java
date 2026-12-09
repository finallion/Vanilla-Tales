package com.lion.occupiedvillages.mixin;

import com.lion.occupiedvillages.access.CaptiveMark;
import com.lion.occupiedvillages.village.CaptiveHold;
import com.lion.occupiedvillages.village.VillageRecord;
import com.lion.occupiedvillages.village.VillageState;
import com.lion.occupiedvillages.village.VillageStatus;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// Carries the captive marker on any mob held inside an occupied village.
@Mixin(MobEntity.class)
public abstract class MobEntityCaptiveMixin implements CaptiveMark {
    @Unique
    private static final String KEY = "occupied_villages:captive";

    @Unique
    private boolean occupiedVillages$captive;
    @Unique
    private long occupiedVillages$village;

    @Override
    public long occupiedVillages$getCaptiveVillage() {
        return this.occupiedVillages$village;
    }

    @Override
    public void occupiedVillages$setCaptiveVillage(long villageKey) {
        this.occupiedVillages$village = villageKey;
        this.occupiedVillages$captive = true;
    }

    @Override
    public boolean occupiedVillages$isCaptive() {
        return this.occupiedVillages$captive;
    }

    @Override
    public void occupiedVillages$tryRelease(ServerWorld world) {
        if (!this.occupiedVillages$captive) {
            return;
        }

        VillageRecord record = VillageState.get(world).get(this.occupiedVillages$village);

        if (record != null && record.status != VillageStatus.LIBERATED) {
            return;
        }

        this.occupiedVillages$captive = false;
        ((MobEntity) (Object) this).setAiDisabled(false);
        CaptiveHold.release((MobEntity) (Object) this);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void occupiedVillages$releaseOnTick(CallbackInfo ci) {
        if (!this.occupiedVillages$captive) {
            return;
        }

        MobEntity self = (MobEntity) (Object) this;

        if (self.getWorld() instanceof ServerWorld world) {
            this.occupiedVillages$tryRelease(world);
        }

        if (this.occupiedVillages$captive) {
            // A captive with an attack-profession brain never fights its own garrison.
            self.getBrain().forget(MemoryModuleType.ATTACK_TARGET);
        }
    }

    @Inject(method = "writeCustomDataToNbt", at = @At("TAIL"))
    private void occupiedVillages$write(NbtCompound nbt, CallbackInfo ci) {
        if (this.occupiedVillages$captive) {
            nbt.putLong(KEY, this.occupiedVillages$village);
        }
    }

    @Inject(method = "readCustomDataFromNbt", at = @At("TAIL"))
    private void occupiedVillages$read(NbtCompound nbt, CallbackInfo ci) {
        if (nbt.contains(KEY, NbtElement.LONG_TYPE)) {
            this.occupiedVillages$village = nbt.getLong(KEY);
            this.occupiedVillages$captive = true;
        }
    }
}
