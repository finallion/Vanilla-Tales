package com.lion.bondedpairs.mixin;

import com.lion.bondedpairs.NaturalBonding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.ChunkAccess;

@Mixin(NaturalSpawner.class)
public abstract class SpawnHelperMixin {
    @Unique
    private static final String TARGET_METHOD =
            "spawnCategoryForPosition(Lnet/minecraft/world/entity/MobCategory;Lnet/minecraft/server/level/ServerLevel;"
                    + "Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/core/BlockPos;"
                    + "Lnet/minecraft/world/level/NaturalSpawner$SpawnPredicate;Lnet/minecraft/world/level/NaturalSpawner$AfterSpawnCallback;)V";

    @Unique
    private static final ThreadLocal<List<Mob>> bondedPairs$spawned = ThreadLocal.withInitial(ArrayList::new);

    @Inject(method = TARGET_METHOD, at = @At("HEAD"), require = 0)
    private static void bondedPairs$startGroup(
            MobCategory group,
            ServerLevel world,
            ChunkAccess chunk,
            BlockPos pos,
            NaturalSpawner.SpawnPredicate checker,
            NaturalSpawner.AfterSpawnCallback runner,
            CallbackInfo ci
    ) {
        bondedPairs$spawned.get().clear();
    }

    @ModifyArg(
            method = TARGET_METHOD,
            index = 0,
            require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/NaturalSpawner$AfterSpawnCallback;run(Lnet/minecraft/world/entity/Mob;Lnet/minecraft/world/level/chunk/ChunkAccess;)V")
    )
    private static Mob bondedPairs$collect(Mob mob) {
        bondedPairs$spawned.get().add(mob);
        return mob;
    }

    @Inject(method = TARGET_METHOD, at = @At("RETURN"), require = 0)
    private static void bondedPairs$tryBond(
            MobCategory group,
            ServerLevel world,
            ChunkAccess chunk,
            BlockPos pos,
            NaturalSpawner.SpawnPredicate checker,
            NaturalSpawner.AfterSpawnCallback runner,
            CallbackInfo ci
    ) {
        List<Mob> spawned = bondedPairs$spawned.get();
        NaturalBonding.tryBond(world, spawned);
        spawned.clear();
    }
}
