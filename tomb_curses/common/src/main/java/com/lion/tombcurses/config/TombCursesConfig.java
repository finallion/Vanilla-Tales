package com.lion.tombcurses.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.lion.tombcurses.TombCurses;
import com.lion.tombcurses.platform.ConfigDirectory;
import net.minecraft.util.math.MathHelper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class TombCursesConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static final double DEFAULT_MUMMY_HEALTH = 40.0;

    public boolean enabled = true;
    public int stalkDistance = 48;
    public int relocateSeconds = 30;
    public boolean endsOnPlayerDeath = true;
    public double mummyHealth = DEFAULT_MUMMY_HEALTH;

    private static TombCursesConfig instance = new TombCursesConfig();

    public static TombCursesConfig get() {
        return instance;
    }

    private static Path file() {
        return ConfigDirectory.get().resolve(TombCurses.MOD_ID + ".json");
    }

    public static void load() {
        Path file = file();
        boolean parseFailed = false;
        try {
            if (Files.exists(file)) {
                TombCursesConfig loaded = GSON.fromJson(Files.readString(file), TombCursesConfig.class);

                if (loaded != null) {
                    instance = loaded;
                }
            }
        } catch (IOException | JsonSyntaxException e) {
            TombCurses.LOGGER.error("Could not read {}, using defaults", file, e);
            parseFailed = true;
        }
        instance.stalkDistance = MathHelper.clamp(instance.stalkDistance, 24, 128);
        instance.relocateSeconds = MathHelper.clamp(instance.relocateSeconds, 5, 600);

        if (!Double.isFinite(instance.mummyHealth)) {
            instance.mummyHealth = DEFAULT_MUMMY_HEALTH;
        }

        instance.mummyHealth = MathHelper.clamp(instance.mummyHealth, 1.0, 1024.0);

        if (!parseFailed) {
            save();
        }
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(instance));
        } catch (IOException | RuntimeException e) {
            TombCurses.LOGGER.error("Could not write {}", file(), e);
        }
    }
}
