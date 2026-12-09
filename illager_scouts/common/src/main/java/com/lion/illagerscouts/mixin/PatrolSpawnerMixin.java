package com.lion.illagerscouts.mixin;

import com.lion.illagerscouts.village.ForecastService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.PatrollingMonster;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.PatrolSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PatrolSpawner.class)
public abstract class PatrolSpawnerMixin {

    @Inject(method = "spawnPatrolMember", at = @At("HEAD"), cancellable = true)
    private void illagerScouts$forecastInsteadOfSpawn(
            ServerLevel world,
            BlockPos pos,
            RandomSource random,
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
    private boolean illagerScouts$vanillaWouldSpawn(ServerLevel world, BlockPos pos, RandomSource random) {
        BlockState state = world.getBlockState(pos);
        return NaturalSpawner.isValidEmptySpawnBlock(world, pos, state, state.getFluidState(), EntityTypes.PILLAGER)
                && PatrollingMonster.checkPatrollingMonsterSpawnRules(EntityTypes.PILLAGER, world, EntitySpawnReason.PATROL, pos, random);
    }
}
