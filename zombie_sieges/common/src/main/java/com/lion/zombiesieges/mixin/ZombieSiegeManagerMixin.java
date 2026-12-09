package com.lion.zombiesieges.mixin;

import com.lion.zombiesieges.siege.SiegeManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.village.ZombieSiegeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ZombieSiegeManager.class)
public abstract class ZombieSiegeManagerMixin {
    @Shadow
    private int remaining;
    @Shadow
    private int startX;
    @Shadow
    private int startY;
    @Shadow
    private int startZ;

    @Inject(method = "spawn(Lnet/minecraft/server/world/ServerWorld;)Z", at = @At("RETURN"))
    private void zombiesieges$onSiegeDecided(ServerWorld world, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() || this.remaining <= 0) {
            return;
        }

        PlayerEntity player = zombiesieges$findNearbyPlayer(world);

        if (player == null) {
            return;
        }

        BlockPos origin = new BlockPos(this.startX, this.startY, this.startZ);
        BlockPos center = SiegeManager.findCenter(world, player.getBlockPos());
        SiegeManager.get(world).startSiege(world, center, origin);
        this.remaining = 0;
    }

    @Unique
    private PlayerEntity zombiesieges$findNearbyPlayer(ServerWorld world) {
        for (PlayerEntity player : world.getPlayers()) {
            BlockPos pos = player.getBlockPos();

            if (!player.isSpectator() && world.isNearOccupiedPointOfInterest(pos)
                    && !world.getBiome(pos).isIn(BiomeTags.WITHOUT_ZOMBIE_SIEGES)) {
                return player;
            }
        }
        return null;
    }
}
