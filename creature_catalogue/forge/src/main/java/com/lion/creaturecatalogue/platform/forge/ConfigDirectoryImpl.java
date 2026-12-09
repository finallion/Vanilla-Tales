package com.lion.creaturecatalogue.platform.forge;

import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.file.Path;

public final class ConfigDirectoryImpl {
    private ConfigDirectoryImpl() {}

    public static Path get() {
        return FMLPaths.CONFIGDIR.get();
    }
}
