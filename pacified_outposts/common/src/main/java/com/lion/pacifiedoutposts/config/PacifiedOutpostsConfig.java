package com.lion.pacifiedoutposts.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.lion.pacifiedoutposts.PacifiedOutposts;
import com.lion.pacifiedoutposts.platform.ConfigDirectory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class PacifiedOutpostsConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int DEFAULT_RETAKE_SECONDS = 10;

    public boolean enabled = true;
    public boolean canBeRetaken = true;
    public int retakeSeconds = DEFAULT_RETAKE_SECONDS;
    public boolean fireworks = true;

    private static PacifiedOutpostsConfig instance = new PacifiedOutpostsConfig();

    public static PacifiedOutpostsConfig get() {
        return instance;
    }

    private static Path file() {
        return ConfigDirectory.get().resolve(PacifiedOutposts.MOD_ID + ".json");
    }

    public static void load() {
        Path file = file();
        try {
            if (!Files.exists(file)) {
                save();
            } else {
                PacifiedOutpostsConfig loaded = GSON.fromJson(Files.readString(file), PacifiedOutpostsConfig.class);

                if (loaded != null) {
                    instance = loaded;
                }
            }
        } catch (IOException | JsonSyntaxException e) {
            PacifiedOutposts.LOGGER.error("Could not read {}, using defaults", file, e);
        }

        if (instance.retakeSeconds < 1 || instance.retakeSeconds > 3600) {
            instance.retakeSeconds = DEFAULT_RETAKE_SECONDS;
        }
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(instance));
        } catch (IOException | RuntimeException e) {
            PacifiedOutposts.LOGGER.error("Could not write {}", file(), e);
        }
    }
}
