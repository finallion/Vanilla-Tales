package com.lion.ghostcrews.api;

import com.lion.ghostcrews.wreck.WreckNaming;

public final class ShipNames {
    private ShipNames() {}

    public static String shipName(long seed, long key) {
        return WreckNaming.generate(seed, key).shipName();
    }
}
