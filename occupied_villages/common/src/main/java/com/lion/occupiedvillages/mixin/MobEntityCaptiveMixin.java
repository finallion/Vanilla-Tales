package com.lion.occupiedvillages.mixin;

import com.lion.occupiedvillages.access.CaptiveMark;
import com.lion.occupiedvillages.village.CaptiveHold;
import com.lion.occupiedvillages.village.VillageRecord;
import com.lion.occupiedvillages.village.VillageState;
import com.lion.occupiedvillages.village.VillageStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// Carries the captive marker on any mob held inside an occupied village.
@Mixin(Mob.class)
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
    public void occupiedVillages$tryRelease(ServerLevel world) {
        if (!this.occupiedVillages$captive) {
            return;
        }

        VillageRecord record = VillageState.get(world).get(this.occupiedVillages$village);

        if (record != null && record.status != VillageStatus.LIBERATED) {
            return;
        }

        this.occupiedVillages$captive = false;
        ((Mob) (Object) this).setNoAi(false);
        CaptiveHold.release((Mob) (Object) this);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void occupiedVillages$releaseOnTick(CallbackInfo ci) {
        if (!this.occupiedVillages$captive) {
            return;
        }

        Mob self = (Mob) (Object) this;

        if (self.level() instanceof ServerLevel world) {
            this.occupiedVillages$tryRelease(world);
        }

        if (this.occupiedVillages$captive) {
            // A captive with an attack-profession brain never fights its own garrison.
            self.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
        }
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void occupiedVillages$write(ValueOutput view, CallbackInfo ci) {
        if (this.occupiedVillages$captive) {
            view.putLong(KEY, this.occupiedVillages$village);
        }
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void occupiedVillages$read(ValueInput view, CallbackInfo ci) {
        view.getLong(KEY).ifPresent(village -> {
            this.occupiedVillages$village = village;
            this.occupiedVillages$captive = true;
        });
    }
}
