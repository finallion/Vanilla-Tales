package com.lion.ghostcrews.api;

import com.lion.ghostcrews.wreck.WreckManager;
import com.lion.ghostcrews.wreck.WreckNaming;
import com.lion.ghostcrews.wreck.WreckState;
import net.minecraft.server.level.ServerLevel;

public final class ShipNames {
    private ShipNames() {}

    public static String shipName(long seed, long key) {
        return WreckNaming.generate(seed, key).shipName();
    }

    public static String shipName(ServerLevel world, long key) {
        return WreckManager.identity(world, WreckState.get(world), key).shipName();
    }
}
