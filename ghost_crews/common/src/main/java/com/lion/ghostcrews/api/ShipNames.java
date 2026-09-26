package com.lion.ghostcrews.api;

import com.lion.ghostcrews.wreck.WreckNaming;

/// Stable read-only entry point for other mods to read a wreck's generated ship name.
public final class ShipNames {
    private ShipNames() {}

    public static String shipName(long seed, long key) {
        return WreckNaming.generate(seed, key).shipName();
    }
}
