package com.lion.hermithuts.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.lion.hermithuts.HermitHuts;
import com.lion.hermithuts.platform.ConfigDirectory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class HermitHutsConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static HermitHutsConfig instance = new HermitHutsConfig();

    public boolean enabled = true;
    public boolean nameVisible = true;

    public static HermitHutsConfig get() {
        return instance;
    }

    private static Path file() {
        return ConfigDirectory.get().resolve(HermitHuts.MOD_ID + ".json");
    }

    public static void load() {
        Path file = file();
        boolean parseFailed = false;
        try {
            if (Files.exists(file)) {
                HermitHutsConfig loaded = GSON.fromJson(Files.readString(file), HermitHutsConfig.class);

                if (loaded != null) {
                    instance = loaded;
                }
            }
        } catch (IOException | JsonSyntaxException e) {
            HermitHuts.LOGGER.error("Could not read {}, keeping defaults", file, e);
            parseFailed = true;
        }

        if (!parseFailed) {
            save();
        }
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(instance));
        } catch (IOException | RuntimeException e) {
            HermitHuts.LOGGER.error("Could not write {}", file(), e);
        }
    }
}
