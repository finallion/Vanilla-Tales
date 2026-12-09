package com.lion.occupiedvillages.mixin;

import com.lion.occupiedvillages.access.GarrisonMark;
import com.lion.occupiedvillages.config.OccupiedVillagesConfig;
import com.lion.occupiedvillages.village.VillageState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.raid.RaiderEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// A garrison mob that spots a player sounds the alarm for the whole garrison.
@Mixin(MobEntity.class)
public abstract class MobEntitySetTargetMixin {

    @Inject(method = "setTarget", at = @At("TAIL"))
    private void occupiedVillages$triggerAlarm(@Nullable LivingEntity target, CallbackInfo ci) {
        if (!(((Object) this) instanceof RaiderEntity raider) || raider.getEntityWorld().isClient()) {
            return;
        }

        if (!(target instanceof ServerPlayerEntity player)) {
            return;
        }

        GarrisonMark mark = (GarrisonMark) raider;

        if (!mark.occupiedVillages$isGarrison()) {
            return;
        }

        ServerWorld world = (ServerWorld) raider.getEntityWorld();
        VillageState.get(world).tryTriggerAlarm(world, mark.occupiedVillages$getGarrisonVillage(), raider.getBlockPos(), player, OccupiedVillagesConfig.get());
    }
}
