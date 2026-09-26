package com.lion.wayfarerslandmarks.platform.fabric;

import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Path;

public final class ConfigDirectoryImpl {
    private ConfigDirectoryImpl() {}

    public static Path get() {
        return FabricLoader.getInstance().getConfigDir();
    }
}
