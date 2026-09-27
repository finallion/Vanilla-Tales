package com.lion.wayfarerslandmarks.platform.neoforge;

import net.neoforged.fml.loading.FMLPaths;

import java.nio.file.Path;

public final class ConfigDirectoryImpl {
    private ConfigDirectoryImpl() {}

    public static Path get() {
        return FMLPaths.CONFIGDIR.get();
    }
}
