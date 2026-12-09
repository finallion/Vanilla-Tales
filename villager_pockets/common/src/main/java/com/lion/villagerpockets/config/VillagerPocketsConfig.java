package com.lion.villagerpockets.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.lion.villagerpockets.VillagerPockets;
import com.lion.villagerpockets.platform.ConfigDirectory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class VillagerPocketsConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static VillagerPocketsConfig instance = new VillagerPocketsConfig();

    public boolean enabled = true;
    public boolean includeWanderingTrader = true;
    public boolean editablePockets = false;

    public static VillagerPocketsConfig get() {
        return instance;
    }

    private static Path file() {
        return ConfigDirectory.get().resolve(VillagerPockets.MOD_ID + ".json");
    }

    public static void load() {
        Path file = file();
        boolean parseFailed = false;
        try {
            if (Files.exists(file)) {
                VillagerPocketsConfig loaded = GSON.fromJson(Files.readString(file), VillagerPocketsConfig.class);

                if (loaded != null) {
                    instance = loaded;
                }
            }
        } catch (IOException | JsonSyntaxException e) {
            VillagerPockets.LOGGER.error("Could not read {}, keeping defaults", file, e);
            parseFailed = true;
        }

        if (!parseFailed) {
            save();
        }
    }

    private static void save() {
        try {
            Files.writeString(file(), GSON.toJson(instance));
        } catch (IOException | RuntimeException e) {
            VillagerPockets.LOGGER.error("Could not write {}", file(), e);
        }
    }
}
