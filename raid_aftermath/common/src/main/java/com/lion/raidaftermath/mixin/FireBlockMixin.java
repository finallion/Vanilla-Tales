package com.lion.raidaftermath.mixin;

import com.lion.raidaftermath.recording.DamageRecorder;
import net.minecraft.block.FireBlock;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Group;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// Yarn names the target `trySpreadingFire` on Fabric and `checkBurnOut` on NeoForge. One resolves per loader.
@Mixin(FireBlock.class)
public abstract class FireBlockMixin {
    @Group(name = "fire", min = 1, max = 2)
    @Inject(method = "trySpreadingFire", require = 0, at = {
        @At(value = "INVOKE", target = "Lnet/minecraft/world/World;setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;I)Z"),
        @At(value = "INVOKE", target = "Lnet/minecraft/world/World;removeBlock(Lnet/minecraft/util/math/BlockPos;Z)Z")
    })
    private void raidaftermath$recordVanillaFire(
            World world,
            BlockPos pos,
            int spreadFactor,
            Random random,
            int currentAge,
            CallbackInfo ci
    ) {
        raidaftermath$record(world, pos);
    }

    @Group(name = "fire", min = 1, max = 2)
    @Inject(method = "checkBurnOut", require = 0, at = {
        @At(value = "INVOKE", target = "Lnet/minecraft/world/World;setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;I)Z"),
        @At(value = "INVOKE", target = "Lnet/minecraft/world/World;removeBlock(Lnet/minecraft/util/math/BlockPos;Z)Z")
    })
    private void raidaftermath$recordNeoForgeFire(
            World world,
            BlockPos pos,
            int spreadFactor,
            Random random,
            int currentAge,
            Direction face,
            CallbackInfo ci
    ) {
        raidaftermath$record(world, pos);
    }

    @Unique
    private static void raidaftermath$record(World world, BlockPos pos) {
        if (world instanceof ServerWorld serverWorld) {
            DamageRecorder.recordFireBlock(serverWorld, pos);
        }
    }
}
