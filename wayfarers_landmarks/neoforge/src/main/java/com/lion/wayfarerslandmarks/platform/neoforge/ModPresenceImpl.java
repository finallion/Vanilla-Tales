package com.lion.wayfarerslandmarks.platform.forge;

import net.minecraftforge.fml.ModList;

public final class ModPresenceImpl {
    private ModPresenceImpl() {}

    public static boolean isLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }
}
