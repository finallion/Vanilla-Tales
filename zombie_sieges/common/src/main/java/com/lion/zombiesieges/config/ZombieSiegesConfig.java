package com.lion.zombiesieges.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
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
        Path file = file();
        boolean parseFailed = false;
        try {
            if (Files.exists(file)) {
                ZombieSiegesConfig loaded = GSON.fromJson(Files.readString(file), ZombieSiegesConfig.class);

                if (loaded != null) {
                    instance = loaded;
                }
            }
        } catch (IOException | JsonParseException e) {
            ZombieSieges.LOGGER.error("Could not read {}, using defaults", file, e);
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
            ZombieSieges.LOGGER.error("Could not write {}", file(), e);
        }
    }

    private void clamp() {
        if (!Double.isFinite(nextWaveThreshold)) {
            nextWaveThreshold = 0.25;
        }

        waves = MathHelper.clamp(waves, 1, 20);
        zombiesPerWave = MathHelper.clamp(zombiesPerWave, 1, 100);
        xpPerPlayer = Math.max(0, xpPerPlayer);
        nextWaveThreshold = MathHelper.clamp(nextWaveThreshold, 0.0, 1.0);
        nextWaveDelaySeconds = Math.max(0, nextWaveDelaySeconds);
    }
}
