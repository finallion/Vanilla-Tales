package com.lion.bondedpairs.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.lion.bondedpairs.BondNames;
import com.lion.bondedpairs.BondedPairs;
import com.lion.bondedpairs.platform.ConfigDirectory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class BondedPairsConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static BondedPairsConfig instance = new BondedPairsConfig();

    public double bondChance = 0.05;
    public double partnerShare = 0.5;
    public int vengeanceSeconds = 120;
    public boolean threadParticles = true;
    public List<String> names = new ArrayList<>(BondNames.DEFAULT_NAMES);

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
        instance.partnerShare = Math.max(0.0, Math.min(1.0, instance.partnerShare));
        instance.vengeanceSeconds = Math.max(0, instance.vengeanceSeconds);
        List<String> names = instance.names == null ? List.of() : instance.names.stream()
                .filter(name -> name != null && !name.isBlank()).map(String::trim).toList();
        instance.names = new ArrayList<>(names.isEmpty() ? BondNames.DEFAULT_NAMES : names);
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
