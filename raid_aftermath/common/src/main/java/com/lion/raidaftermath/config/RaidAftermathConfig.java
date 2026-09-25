package com.lion.raidaftermath.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.lion.raidaftermath.RaidAftermath;
import com.lion.raidaftermath.platform.ConfigDirectory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class RaidAftermathConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static RaidAftermathConfig instance = new RaidAftermathConfig();

    public boolean payFromChests = false;
    public int maxWorkersPerVillage = 3;
    public int workTicks = 60;

    public static RaidAftermathConfig get() {
        return instance;
    }

    private static Path file() {
        return ConfigDirectory.get().resolve(RaidAftermath.MOD_ID + ".json");
    }

    public static void load() {
        try {
            if (Files.exists(file())) {
                RaidAftermathConfig loaded = GSON.fromJson(Files.readString(file()), RaidAftermathConfig.class);
                if (loaded != null) instance = loaded;
            }
        } catch (IOException | JsonSyntaxException e) {
            RaidAftermath.LOGGER.error("Could not read {}, keeping defaults", file(), e);
            instance = new RaidAftermathConfig();
        }
        instance.clamp();
        save();
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(instance));
        } catch (IOException e) {
            RaidAftermath.LOGGER.error("Could not write {}", file(), e);
        }
    }

    private void clamp() {
        maxWorkersPerVillage = Math.max(1, maxWorkersPerVillage);
        workTicks = Math.max(1, workTicks);
    }
}
