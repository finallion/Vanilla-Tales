package com.lion.occupiedvillages.village;

import com.lion.occupiedvillages.access.CaptiveMark;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;

/// A captive mob is held, not for trade, talk or pickup by another mod.
public final class CaptiveInteraction {
    private CaptiveInteraction() {}

    public static boolean blocks(PlayerEntity player, Entity target) {
        if (!(target instanceof CaptiveMark mark)) return false;
        if (target.getWorld() instanceof ServerWorld world) {
            mark.occupiedVillages$tryRelease(world);
        }
        if (!mark.occupiedVillages$isCaptive()) return false;
        if (!target.getWorld().isClient) {
            player.sendMessage(Text.translatableWithFallback("occupied_villages.captive.held", "This villager is held captive."), true);
        }
        return true;
    }
}
