package com.lion.raidaftermath.mixin;

import com.lion.raidaftermath.recording.DamageRecorder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FireBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Group;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// NeoForge adds a Direction parameter to `checkBurnOut`. Only one handler matches each loader.
@Mixin(FireBlock.class)
public abstract class FireBlockMixin {
    @Group(name = "fire", min = 1, max = 2)
    @Inject(method = "checkBurnOut(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;ILnet/minecraft/util/RandomSource;I)V", require = 0, at = {
        @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"),
        @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z")
    })
    private void raidaftermath$recordVanillaFire(
            Level world,
            BlockPos pos,
            int spreadFactor,
            RandomSource random,
            int currentAge,
            CallbackInfo ci
    ) {
        raidaftermath$record(world, pos);
    }

    @Group(name = "fire", min = 1, max = 2)
    @Inject(method = "checkBurnOut(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;ILnet/minecraft/util/RandomSource;ILnet/minecraft/core/Direction;)V", require = 0, at = {
        @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"),
        @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z")
    })
    private void raidaftermath$recordNeoForgeFire(
            Level world,
            BlockPos pos,
            int spreadFactor,
            RandomSource random,
            int currentAge,
            Direction face,
            CallbackInfo ci
    ) {
        raidaftermath$record(world, pos);
    }

    @Unique
    private static void raidaftermath$record(Level world, BlockPos pos) {
        if (world instanceof ServerLevel serverWorld) {
            DamageRecorder.recordFireBlock(serverWorld, pos);
        }
    }
}
