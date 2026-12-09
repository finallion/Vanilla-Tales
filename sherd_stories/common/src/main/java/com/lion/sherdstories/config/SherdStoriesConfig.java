package com.lion.sherdstories.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.lion.sherdstories.SherdStories;
import com.lion.sherdstories.platform.ConfigDirectory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class SherdStoriesConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static SherdStoriesConfig instance = new SherdStoriesConfig();

    public boolean chatOnUse = true;
    public boolean glint = true;

    public static SherdStoriesConfig get() {
        return instance;
    }

    private static Path file() {
        return ConfigDirectory.get().resolve(SherdStories.MOD_ID + ".json");
    }

    public static void load() {
        Path file = file();
        boolean parseFailed = false;
        try {
            if (Files.exists(file)) {
                SherdStoriesConfig loaded = GSON.fromJson(Files.readString(file), SherdStoriesConfig.class);

                if (loaded != null) {
                    instance = loaded;
                }
            }
        } catch (IOException | JsonSyntaxException e) {
            SherdStories.LOGGER.error("Could not read {}, keeping defaults", file, e);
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
            SherdStories.LOGGER.error("Could not write {}", file(), e);
        }
    }
}
