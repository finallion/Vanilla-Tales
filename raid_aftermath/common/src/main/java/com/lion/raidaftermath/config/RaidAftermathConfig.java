package com.lion.raidaftermath.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.lion.raidaftermath.RaidAftermath;
import com.lion.raidaftermath.platform.ConfigDirectory;
import net.minecraft.util.math.MathHelper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class RaidAftermathConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static RaidAftermathConfig instance = new RaidAftermathConfig();

    public boolean payFromChests = false;
    public int maxWorkersPerVillage = 5;
    public int workTicks = 60;
    public int abandonAfterDays = 3;

    public static RaidAftermathConfig get() {
        return instance;
    }

    private static Path file() {
        return ConfigDirectory.get().resolve(RaidAftermath.MOD_ID + ".json");
    }

    public static void load() {
        Path file = file();
        boolean parseFailed = false;
        try {
            if (Files.exists(file)) {
                RaidAftermathConfig loaded = GSON.fromJson(Files.readString(file), RaidAftermathConfig.class);

                if (loaded != null) {
                    instance = loaded;
                }
            }
        } catch (IOException | JsonSyntaxException e) {
            RaidAftermath.LOGGER.error("Could not read {}, using defaults", file, e);
            parseFailed = true;
        }
        instance.clamp();

        if (!parseFailed) {
            save();
        }
    }

    private static void save() {
        try {
            Files.writeString(file(), GSON.toJson(instance));
        } catch (IOException | RuntimeException e) {
            RaidAftermath.LOGGER.error("Could not write {}", file(), e);
        }
    }

    private void clamp() {
        maxWorkersPerVillage = MathHelper.clamp(maxWorkersPerVillage, 1, 16);
        workTicks = MathHelper.clamp(workTicks, 1, 6000);
        abandonAfterDays = MathHelper.clamp(abandonAfterDays, 1, 30);
    }
}
