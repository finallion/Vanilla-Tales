package com.lion.ghostcrews.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.lion.ghostcrews.GhostCrews;
import com.lion.ghostcrews.platform.ConfigDirectory;
import net.minecraft.util.math.MathHelper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class GhostCrewsConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static GhostCrewsConfig instance = new GhostCrewsConfig();

    public int respawnCooldownTicks = 6000;
    public double hatChance = 0.1;
    public int activationRange = 48;

    public static GhostCrewsConfig get() {
        return instance;
    }

    private static Path file() {
        return ConfigDirectory.get().resolve(GhostCrews.MOD_ID + ".json");
    }

    public static void load() {
        Path file = file();
        boolean parseFailed = false;
        try {
            if (Files.exists(file)) {
                GhostCrewsConfig loaded = GSON.fromJson(Files.readString(file), GhostCrewsConfig.class);
                if (loaded != null) instance = loaded;
            }
        } catch (IOException | JsonSyntaxException e) {
            GhostCrews.LOGGER.error("Could not read {}, using defaults", file, e);
            parseFailed = true;
        }
        instance.respawnCooldownTicks = Math.max(0, instance.respawnCooldownTicks);
        instance.hatChance = MathHelper.clamp(instance.hatChance, 0.0, 1.0);
        instance.activationRange = MathHelper.clamp(instance.activationRange, 16, 128);
        if (!parseFailed) save();
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(instance));
        } catch (IOException e) {
            GhostCrews.LOGGER.error("Could not write {}", file(), e);
        }
    }
}
