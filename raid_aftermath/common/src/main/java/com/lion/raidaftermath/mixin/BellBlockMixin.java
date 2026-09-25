package com.lion.raidaftermath.mixin;

import com.lion.raidaftermath.state.RaidAftermathState;
import com.lion.raidaftermath.village.VillageLookup;
import net.minecraft.block.BellBlock;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BellBlock.class)
public abstract class BellBlockMixin {
    @Inject(
        method = "ring(Lnet/minecraft/world/World;Lnet/minecraft/block/BlockState;Lnet/minecraft/util/hit/BlockHitResult;Lnet/minecraft/entity/player/PlayerEntity;Z)Z",
        at = @At("RETURN")
    )
    private void raidaftermath$announceDamage(World world, BlockState state, BlockHitResult hitResult, @Nullable PlayerEntity player,
                                               boolean checkHitPos, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() || !(player instanceof ServerPlayerEntity serverPlayer) || !(world instanceof ServerWorld serverWorld)) return;
        BlockPos bellPos = hitResult.getBlockPos();
        VillageLookup.findStart(serverWorld, bellPos).ifPresent(start -> {
            int houses = RaidAftermathState.get(serverWorld).houseCountFor(VillageLookup.villageKey(start));
            if (houses == 0) return;
            String message = houses == 1 ? "1 house damaged" : houses + " houses damaged";
            serverPlayer.sendMessage(Text.literal(message), true);
        });
    }
}
