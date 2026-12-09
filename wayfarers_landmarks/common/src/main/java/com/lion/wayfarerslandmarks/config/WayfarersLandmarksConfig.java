package com.lion.wayfarerslandmarks.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.lion.wayfarerslandmarks.WayfarersLandmarks;
import com.lion.wayfarerslandmarks.platform.ConfigDirectory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class WayfarersLandmarksConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static WayfarersLandmarksConfig instance = new WayfarersLandmarksConfig();

    public int showAgainAfterMinutes = 0;
    public boolean alwaysShowFullTitle = false;

    public boolean lootHint = true;
    public boolean lootedHint = true;
    public boolean trapsHint = true;
    public boolean spawnersHint = true;
    public boolean biomeHint = true;
    public boolean monstersHint = true;
    public boolean redstoneHint = true;
    public boolean hiddenContainersHint = true;
    public boolean archaeologyHint = true;

    public static WayfarersLandmarksConfig get() {
        return instance;
    }

    private static Path file() {
        return ConfigDirectory.get().resolve(WayfarersLandmarks.MOD_ID + ".json");
    }

    public static void load() {
        Path file = file();
        boolean parseFailed = false;
        try {
            if (Files.exists(file)) {
                WayfarersLandmarksConfig loaded = GSON.fromJson(Files.readString(file), WayfarersLandmarksConfig.class);

                if (loaded != null) {
                    instance = loaded;
                }
            }
        } catch (IOException | JsonSyntaxException e) {
            WayfarersLandmarks.LOGGER.error("Could not read {}, using defaults", file, e);
            parseFailed = true;
        }
        instance.showAgainAfterMinutes = Math.max(0, instance.showAgainAfterMinutes);

        if (!parseFailed) {
            save();
        }
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(instance));
        } catch (IOException | RuntimeException e) {
            WayfarersLandmarks.LOGGER.error("Could not write {}", file(), e);
        }
    }
}
