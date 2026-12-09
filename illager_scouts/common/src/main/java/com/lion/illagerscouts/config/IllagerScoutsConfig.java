package com.lion.illagerscouts.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.lion.illagerscouts.IllagerScouts;
import com.lion.illagerscouts.platform.ConfigDirectory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class IllagerScoutsConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static IllagerScoutsConfig instance = new IllagerScoutsConfig();

    public int leadDays = 2;
    public int villageSearchRadius = 160;
    public int fleeDistance = 12;
    public int golemFleeDistance = 20;
    public int extraPatrolMembersMin = 1;
    public int extraPatrolMembersMax = 3;
    public double evokerChanceHard = 0.25;
    public int vindicators = 2;

    public static IllagerScoutsConfig get() {
        return instance;
    }

    private static Path file() {
        return ConfigDirectory.get().resolve(IllagerScouts.MOD_ID + ".json");
    }

    public static void load() {
        Path file = file();
        boolean parseFailed = false;
        try {
            if (Files.exists(file)) {
                IllagerScoutsConfig loaded = GSON.fromJson(Files.readString(file), IllagerScoutsConfig.class);

                if (loaded != null) {
                    instance = loaded;
                }
            }
        } catch (IOException | JsonSyntaxException e) {
            IllagerScouts.LOGGER.error("Could not read {}, using defaults", file, e);
            parseFailed = true;
        }
        instance.clamp();

        if (!parseFailed) {
            save();
        }
    }

    private void clamp() {
        leadDays = Math.min(30, Math.max(1, leadDays));
        villageSearchRadius = Math.min(256, Math.max(1, villageSearchRadius));
        fleeDistance = Math.min(32, Math.max(1, fleeDistance));
        golemFleeDistance = Math.min(32, Math.max(1, golemFleeDistance));
        extraPatrolMembersMin = Math.min(10, Math.max(0, extraPatrolMembersMin));
        extraPatrolMembersMax = Math.min(10, Math.max(extraPatrolMembersMin, extraPatrolMembersMax));
        evokerChanceHard = Math.min(1.0, Math.max(0.0, evokerChanceHard));
        vindicators = Math.min(10, Math.max(0, vindicators));
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(instance));
        } catch (IOException | RuntimeException e) {
            IllagerScouts.LOGGER.error("Could not write {}", file(), e);
        }
    }
}
