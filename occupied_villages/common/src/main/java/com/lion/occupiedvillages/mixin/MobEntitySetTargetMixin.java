package com.lion.occupiedvillages.mixin;

import com.lion.occupiedvillages.access.GarrisonMark;
import com.lion.occupiedvillages.config.OccupiedVillagesConfig;
import com.lion.occupiedvillages.village.VillageState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.raid.Raider;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// A garrison mob that spots a player sounds the alarm for the whole garrison.
@Mixin(Mob.class)
public abstract class MobEntitySetTargetMixin {

    @Inject(method = "setTarget", at = @At("TAIL"))
    private void occupiedVillages$triggerAlarm(@Nullable LivingEntity target, CallbackInfo ci) {
        if (!(((Object) this) instanceof Raider raider) || raider.level().isClientSide()) {
            return;
        }

        if (!(target instanceof ServerPlayer player)) {
            return;
        }

        GarrisonMark mark = (GarrisonMark) raider;

        if (!mark.occupiedVillages$isGarrison()) {
            return;
        }

        ServerLevel world = (ServerLevel) raider.level();
        VillageState.get(world).tryTriggerAlarm(world, mark.occupiedVillages$getGarrisonVillage(), raider.blockPosition(), player, OccupiedVillagesConfig.get());
    }
}
