package com.lion.zombiesieges.mixin;

import com.lion.zombiesieges.siege.SiegeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.ai.village.VillageSiege;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(VillageSiege.class)
public abstract class ZombieSiegeManagerMixin {
    @Shadow
    private int zombiesToSpawn;
    @Shadow
    private int spawnX;
    @Shadow
    private int spawnY;
    @Shadow
    private int spawnZ;

    @Inject(method = "tryToSetupSiege(Lnet/minecraft/server/level/ServerLevel;)Z", at = @At("RETURN"))
    private void zombiesieges$onSiegeDecided(ServerLevel world, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() || this.zombiesToSpawn <= 0) {
            return;
        }

        Player player = zombiesieges$findNearbyPlayer(world);

        if (player == null) {
            return;
        }

        BlockPos origin = new BlockPos(this.spawnX, this.spawnY, this.spawnZ);
        BlockPos center = SiegeManager.findCenter(world, player.blockPosition());
        SiegeManager.get(world).startSiege(world, center, origin);
        this.zombiesToSpawn = 0;
    }

    @Unique
    private Player zombiesieges$findNearbyPlayer(ServerLevel world) {
        for (Player player : world.players()) {
            BlockPos pos = player.blockPosition();

            if (!player.isSpectator() && world.isVillage(pos)
                    && !world.getBiome(pos).is(BiomeTags.WITHOUT_ZOMBIE_SIEGES)) {
                return player;
            }
        }
        return null;
    }
}
