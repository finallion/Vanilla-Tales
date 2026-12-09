package com.lion.bondedpairs.mixin;

import com.lion.bondedpairs.NaturalBonding;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.SpawnHelper;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@Mixin(SpawnHelper.class)
public abstract class SpawnHelperMixin {
    @Unique
    private static final String TARGET_METHOD =
            "spawnEntitiesInChunk(Lnet/minecraft/entity/SpawnGroup;Lnet/minecraft/server/world/ServerWorld;"
                    + "Lnet/minecraft/world/chunk/Chunk;Lnet/minecraft/util/math/BlockPos;"
                    + "Lnet/minecraft/world/SpawnHelper$Checker;Lnet/minecraft/world/SpawnHelper$Runner;)V";

    @Unique
    private static final ThreadLocal<List<MobEntity>> bondedPairs$spawned = ThreadLocal.withInitial(ArrayList::new);

    @Inject(method = TARGET_METHOD, at = @At("HEAD"), require = 0)
    private static void bondedPairs$startGroup(
            SpawnGroup group,
            ServerWorld world,
            Chunk chunk,
            BlockPos pos,
            SpawnHelper.Checker checker,
            SpawnHelper.Runner runner,
            CallbackInfo ci
    ) {
        bondedPairs$spawned.get().clear();
    }

    @ModifyArg(
            method = TARGET_METHOD,
            index = 0,
            require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/SpawnHelper$Runner;run(Lnet/minecraft/entity/mob/MobEntity;Lnet/minecraft/world/chunk/Chunk;)V")
    )
    private static MobEntity bondedPairs$collect(MobEntity mob) {
        bondedPairs$spawned.get().add(mob);
        return mob;
    }

    @Inject(method = TARGET_METHOD, at = @At("RETURN"), require = 0)
    private static void bondedPairs$tryBond(
            SpawnGroup group,
            ServerWorld world,
            Chunk chunk,
            BlockPos pos,
            SpawnHelper.Checker checker,
            SpawnHelper.Runner runner,
            CallbackInfo ci
    ) {
        List<MobEntity> spawned = bondedPairs$spawned.get();
        NaturalBonding.tryBond(world, spawned);
        spawned.clear();
    }
}
