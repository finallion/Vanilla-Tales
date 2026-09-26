package com.lion.wayfarerslandmarks.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.lion.wayfarerslandmarks.WayfarersLandmarks;
import com.lion.wayfarerslandmarks.platform.ConfigDirectory;
import net.minecraft.util.math.MathHelper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class HudConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static HudConfig instance = new HudConfig();

    public int offsetX = 0;
    public int offsetY = 24;
    public float titleScale = 1.5f;
    public float subtitleScale = 1.0f;
    public int titleColor = 0xFFFFFF;
    public int subtitleColor = 0xC0C0C0;
    public int fadeInTicks = 10;
    public int holdTicks = 60;
    public int fadeOutTicks = 20;
    public int iconSize = 16;
    public boolean avoidTravelersTitlesOverlap = true;
    public boolean pinAfterIntro = true;
    public float introSeconds = 3f;

    public boolean showLoot = true;
    public boolean showLooted = true;
    public boolean showTraps = true;
    public boolean showSpawners = true;
    public boolean showBiome = true;
    public boolean showMonsters = true;
    public boolean showRedstone = true;
    public boolean showHiddenContainers = true;
    public boolean showArchaeology = true;

    public static HudConfig get() {
        return instance;
    }

    private static Path file() {
        return ConfigDirectory.get().resolve(WayfarersLandmarks.MOD_ID + "_hud.json");
    }

    public static void load() {
        Path file = file();
        boolean parseFailed = false;
        try {
            if (Files.exists(file)) {
                HudConfig loaded = GSON.fromJson(Files.readString(file), HudConfig.class);
                if (loaded != null) instance = loaded;
            }
        } catch (IOException | JsonSyntaxException e) {
            WayfarersLandmarks.LOGGER.error("Could not read {}, using defaults", file, e);
            parseFailed = true;
        }
        sanitize();
        if (!parseFailed) save();
    }

    /// Gson accepts NaN and Infinity for a float; a non-finite scale would break the HUD scale matrix.
    private static void sanitize() {
        if (!Float.isFinite(instance.titleScale)) instance.titleScale = 1.5f;
        if (!Float.isFinite(instance.subtitleScale)) instance.subtitleScale = 1.0f;
        instance.titleScale = MathHelper.clamp(instance.titleScale, 0.1f, 10f);
        instance.subtitleScale = MathHelper.clamp(instance.subtitleScale, 0.1f, 10f);
        instance.offsetX = MathHelper.clamp(instance.offsetX, -2000, 2000);
        instance.offsetY = MathHelper.clamp(instance.offsetY, -2000, 2000);
        instance.fadeInTicks = MathHelper.clamp(instance.fadeInTicks, 0, 600);
        instance.holdTicks = MathHelper.clamp(instance.holdTicks, 0, 1200);
        instance.fadeOutTicks = MathHelper.clamp(instance.fadeOutTicks, 0, 600);
        instance.iconSize = MathHelper.clamp(instance.iconSize, 4, 64);
        if (!Float.isFinite(instance.introSeconds)) instance.introSeconds = 3f;
        instance.introSeconds = MathHelper.clamp(instance.introSeconds, 0f, 60f);
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(instance));
        } catch (IOException | RuntimeException e) {
            WayfarersLandmarks.LOGGER.error("Could not write {}", file(), e);
        }
    }
}
