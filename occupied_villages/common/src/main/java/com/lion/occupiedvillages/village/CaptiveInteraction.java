package com.lion.occupiedvillages.village;

import com.lion.occupiedvillages.access.CaptiveMark;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

public final class CaptiveInteraction {
    private CaptiveInteraction() {}

    public static boolean blocks(Player player, Entity target) {
        if (!(target instanceof CaptiveMark mark)) {
            return false;
        }

        if (target.level() instanceof ServerLevel world) {
            mark.occupiedVillages$tryRelease(world);
        }

        if (!mark.occupiedVillages$isCaptive()) {
            return false;
        }

        if (!target.level().isClientSide()) {
            player.sendOverlayMessage(Component.translatableWithFallback("occupied_villages.captive.held", "This villager is held captive."));
        }

        return true;
    }
}
