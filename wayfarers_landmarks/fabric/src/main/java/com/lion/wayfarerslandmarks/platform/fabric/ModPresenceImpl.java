package com.lion.wayfarerslandmarks.platform.fabric;

import net.fabricmc.loader.api.FabricLoader;

public final class ModPresenceImpl {
    private ModPresenceImpl() {}

    public static boolean isLoaded(String modId) {
        return FabricLoader.getInstance().isModLoaded(modId);
    }
}
