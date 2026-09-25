package com.lion.golempatrol.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.lion.golempatrol.GolemPatrol;
import com.lion.golempatrol.platform.ConfigDirectory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class GolemPatrolConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static GolemPatrolConfig instance = new GolemPatrolConfig();

    public boolean patrolEnabled = true;
    public boolean nightWatchEnabled = true;
    public boolean escortEnabled = true;
    public boolean bellCallEnabled = true;
    public int bellCallRange = 48;

    public static GolemPatrolConfig get() {
        return instance;
    }

    private static Path file() {
        return ConfigDirectory.get().resolve(GolemPatrol.MOD_ID + ".json");
    }

    public static void load() {
        if (Files.exists(file())) {
            try {
                GolemPatrolConfig loaded = GSON.fromJson(Files.readString(file()), GolemPatrolConfig.class);
                if (loaded != null) instance = loaded;
            } catch (JsonSyntaxException e) {
                GolemPatrol.LOGGER.error("Malformed {}, keeping defaults", file(), e);
            } catch (IOException e) {
                GolemPatrol.LOGGER.error("Could not read {}", file(), e);
            }
        }
        instance.bellCallRange = Math.max(1, Math.min(128, instance.bellCallRange));
        save();
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(instance));
        } catch (IOException e) {
            GolemPatrol.LOGGER.error("Could not write {}", file(), e);
        }
    }
}
