package com.lion.wayfarerslandmarks.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.lion.wayfarerslandmarks.WayfarersLandmarks;
import com.lion.wayfarerslandmarks.platform.ConfigDirectory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class HudConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static HudConfig instance = new HudConfig();

    public int offsetX = 0;
    public int offsetY = 24;
    public float titleScale = 1.5f;
    public float subtitleScale = 1.0f;
    public int titleColor = 0xFFFFFF;
    public int subtitleColor = 0xC0C0C0;
    public int fadeInTicks = 10;
    public int holdTicks = 60;
    public int fadeOutTicks = 20;
    public int iconSize = 16;

    public boolean showLoot = true;
    public boolean showLooted = true;
    public boolean showTraps = true;
    public boolean showSpawners = true;
    public boolean showBiome = true;
    public boolean showMonsters = true;
    public boolean showRedstone = true;
    public boolean showHiddenContainers = true;
    public boolean showArchaeology = true;

    public static HudConfig get() {
        return instance;
    }

    private static Path file() {
        return ConfigDirectory.get().resolve(WayfarersLandmarks.MOD_ID + "_hud.json");
    }

    public static void load() {
        if (Files.exists(file())) {
            try {
                HudConfig loaded = GSON.fromJson(Files.readString(file()), HudConfig.class);
                if (loaded != null) instance = loaded;
            } catch (JsonSyntaxException e) {
                WayfarersLandmarks.LOGGER.error("Malformed {}, keeping defaults", file(), e);
            } catch (IOException e) {
                WayfarersLandmarks.LOGGER.error("Could not read {}", file(), e);
            }
        }
        save();
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(instance));
        } catch (IOException e) {
            WayfarersLandmarks.LOGGER.error("Could not write {}", file(), e);
        }
    }
}
