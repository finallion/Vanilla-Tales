package com.lion.illagerscouts.mixin;

import com.lion.illagerscouts.village.ForecastService;
import net.minecraft.block.BlockState;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.PatrolEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.SpawnHelper;
import net.minecraft.world.spawner.PatrolSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PatrolSpawner.class)
public abstract class PatrolSpawnerMixin {

    @Inject(method = "spawnPillager", at = @At("HEAD"), cancellable = true)
    private void illagerScouts$forecastInsteadOfSpawn(
            ServerWorld world,
            BlockPos pos,
            Random random,
            boolean captain,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (!captain || !illagerScouts$vanillaWouldSpawn(world, pos, random)) {
            return;
        }

        if (ForecastService.createForecast(world, pos, random) == ForecastService.Result.CREATED) {
            cir.setReturnValue(false);
        }
    }

    @Unique
    private boolean illagerScouts$vanillaWouldSpawn(ServerWorld world, BlockPos pos, Random random) {
        BlockState state = world.getBlockState(pos);
        return SpawnHelper.isClearForSpawn(world, pos, state, state.getFluidState(), EntityType.PILLAGER)
                && PatrolEntity.canSpawn(EntityType.PILLAGER, world, SpawnReason.PATROL, pos, random);
    }
}
