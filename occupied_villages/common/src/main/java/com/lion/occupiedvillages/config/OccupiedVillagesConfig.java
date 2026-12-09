package com.lion.occupiedvillages.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.lion.occupiedvillages.OccupiedVillages;
import com.lion.occupiedvillages.platform.ConfigDirectory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class OccupiedVillagesConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static OccupiedVillagesConfig instance = new OccupiedVillagesConfig();

    public double occupiedChance = 0.15;
    public int garrisonMin = 10;
    public int garrisonMax = 20;
    public int activationRange = 96;
    public int alarmCooldownSeconds = 30;
    public int alarmRadius = 24;

    public static OccupiedVillagesConfig get() {
        return instance;
    }

    private static Path file() {
        return ConfigDirectory.get().resolve(OccupiedVillages.MOD_ID + ".json");
    }

    public static void load() {
        Path file = file();
        boolean parseFailed = false;
        try {
            if (Files.exists(file)) {
                OccupiedVillagesConfig loaded = GSON.fromJson(Files.readString(file), OccupiedVillagesConfig.class);

                if (loaded != null) {
                    instance = loaded;
                }
            }
        } catch (IOException | JsonSyntaxException e) {
            OccupiedVillages.LOGGER.error("Could not read {}, using defaults", file, e);
            parseFailed = true;
        }
        instance.clamp();

        if (!parseFailed) {
            save();
        }
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(instance));
        } catch (IOException | RuntimeException e) {
            OccupiedVillages.LOGGER.error("Could not write {}", file(), e);
        }
    }

    private void clamp() {
        if (!Double.isFinite(occupiedChance)) {
            occupiedChance = 0.15;
        }

        occupiedChance = Math.max(0.0, Math.min(1.0, occupiedChance));
        garrisonMin = Math.min(64, Math.max(1, garrisonMin));
        garrisonMax = Math.min(64, Math.max(garrisonMin, garrisonMax));
        activationRange = Math.max(32, Math.min(160, activationRange));
        alarmCooldownSeconds = Math.max(1, alarmCooldownSeconds);
        alarmRadius = Math.max(8, Math.min(64, alarmRadius));
    }
}
