package com.lion.zombiesieges.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.lion.zombiesieges.ZombieSieges;
import com.lion.zombiesieges.platform.ConfigDirectory;
import net.minecraft.util.math.MathHelper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class ZombieSiegesConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static ZombieSiegesConfig instance = new ZombieSiegesConfig();

    public int waves = 2;
    public int zombiesPerWave = 10;
    public boolean bossBar = true;
    public boolean ringBell = true;
    public int xpPerPlayer = 50;
    public double nextWaveThreshold = 0.25;
    public int nextWaveDelaySeconds = 60;

    public static ZombieSiegesConfig get() {
        return instance;
    }

    private static Path file() {
        return ConfigDirectory.get().resolve(ZombieSieges.MOD_ID + ".json");
    }

    public static void load() {
        try {
            if (Files.exists(file())) {
                ZombieSiegesConfig loaded = GSON.fromJson(Files.readString(file()), ZombieSiegesConfig.class);
                if (loaded != null) instance = loaded;
            }
            instance.clamp();
            save();
        } catch (JsonSyntaxException e) {
            ZombieSieges.LOGGER.error("Malformed {}, using defaults", file(), e);
            instance = new ZombieSiegesConfig();
            save();
        } catch (IOException e) {
            ZombieSieges.LOGGER.error("Could not read or write {}", file(), e);
        }
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(instance));
        } catch (IOException e) {
            ZombieSieges.LOGGER.error("Could not write {}", file(), e);
        }
    }

    private void clamp() {
        waves = Math.max(1, waves);
        zombiesPerWave = Math.max(1, zombiesPerWave);
        xpPerPlayer = Math.max(0, xpPerPlayer);
        nextWaveThreshold = MathHelper.clamp(nextWaveThreshold, 0.0, 1.0);
        nextWaveDelaySeconds = Math.max(0, nextWaveDelaySeconds);
    }
}
