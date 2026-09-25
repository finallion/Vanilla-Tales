package com.lion.bondedpairs.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.lion.bondedpairs.BondedPairs;
import com.lion.bondedpairs.platform.ConfigDirectory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class BondedPairsConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static BondedPairsConfig instance = new BondedPairsConfig();

    public double bondChance = 0.05;
    public int vengeanceSeconds = 30;
    public boolean threadParticles = true;

    public static BondedPairsConfig get() {
        return instance;
    }

    private static Path file() {
        return ConfigDirectory.get().resolve(BondedPairs.MOD_ID + ".json");
    }

    public static void load() {
        try {
            if (Files.exists(file())) {
                BondedPairsConfig loaded = GSON.fromJson(Files.readString(file()), BondedPairsConfig.class);
                if (loaded != null) instance = loaded;
            }
        } catch (IOException | JsonSyntaxException e) {
            BondedPairs.LOGGER.error("Could not read {}, using defaults", file(), e);
            instance = new BondedPairsConfig();
        }
        instance.bondChance = Math.max(0.0, Math.min(1.0, instance.bondChance));
        instance.vengeanceSeconds = Math.max(0, instance.vengeanceSeconds);
        save();
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(instance));
        } catch (IOException e) {
            BondedPairs.LOGGER.error("Could not write {}", file(), e);
        }
    }
}
