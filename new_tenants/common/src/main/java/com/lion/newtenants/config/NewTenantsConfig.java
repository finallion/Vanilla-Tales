package com.lion.newtenants.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.lion.newtenants.NewTenants;
import com.lion.newtenants.platform.ConfigDirectory;
import net.minecraft.util.math.MathHelper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class NewTenantsConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final double DEFAULT_HOSTILE_CHANCE = 0.5;
    private static final double DEFAULT_TENANT_CHANCE = 0.5;
    private static final int DEFAULT_SPAWN_RANGE = 128;
    private static final int MIN_SPAWN_RANGE = 48;
    private static final int MAX_SPAWN_RANGE = 256;

    public boolean enabled = true;
    public double hostileChance = DEFAULT_HOSTILE_CHANCE;
    public double tenantChance = DEFAULT_TENANT_CHANCE;
    public boolean respawn = true;
    public int spawnRange = DEFAULT_SPAWN_RANGE;

    private static NewTenantsConfig instance = new NewTenantsConfig();

    public static NewTenantsConfig get() {
        return instance;
    }

    private static Path file() {
        return ConfigDirectory.get().resolve(NewTenants.MOD_ID + ".json");
    }

    public static void load() {
        Path file = file();
        boolean parseFailed = false;
        try {
            if (Files.exists(file)) {
                NewTenantsConfig loaded = GSON.fromJson(Files.readString(file), NewTenantsConfig.class);

                if (loaded != null) {
                    instance = loaded;
                }
            }
        } catch (IOException | JsonSyntaxException e) {
            NewTenants.LOGGER.error("Could not read {}, using defaults", file, e);
            parseFailed = true;
        }

        if (!Double.isFinite(instance.hostileChance)) {
            instance.hostileChance = DEFAULT_HOSTILE_CHANCE;
        }

        if (!Double.isFinite(instance.tenantChance)) {
            instance.tenantChance = DEFAULT_TENANT_CHANCE;
        }

        instance.hostileChance = MathHelper.clamp(instance.hostileChance, 0.0, 1.0);
        instance.tenantChance = MathHelper.clamp(instance.tenantChance, 0.0, 1.0);
        instance.spawnRange = MathHelper.clamp(instance.spawnRange, MIN_SPAWN_RANGE, MAX_SPAWN_RANGE);

        if (!parseFailed) {
            save();
        }
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(instance));
        } catch (IOException | RuntimeException e) {
            NewTenants.LOGGER.error("Could not write {}", file(), e);
        }
    }
}
