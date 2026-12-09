package com.lion.ghostcrews.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.lion.ghostcrews.GhostCrews;
import com.lion.ghostcrews.platform.ConfigDirectory;
import net.minecraft.util.math.MathHelper;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class GhostCrewsConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static final String DEFAULT_SHIP_NAME_PREFIX = "The";
    public static final List<String> DEFAULT_ADJECTIVES = List.of(
            "Pale",
            "Silent",
            "Crimson",
            "Weeping",
            "Hollow",
            "Salted",
            "Bitter",
            "Restless",
            "Drowned",
            "Forgotten",
            "Grim",
            "Wandering"
    );
    public static final List<String> DEFAULT_NOUNS = List.of(
            "Gull",
            "Tern",
            "Maiden",
            "Lantern",
            "Heron",
            "Widow",
            "Albatross",
            "Mermaid",
            "Compass",
            "Tide",
            "Anchor",
            "Siren"
    );
    public static final List<String> DEFAULT_CREW_FIRST_NAMES = List.of(
            "Jonas",
            "Silas",
            "Mara",
            "Fenwick",
            "Perrin",
            "Isolde",
            "Garrick",
            "Wren",
            "Cobb",
            "Thistle",
            "Vance",
            "Orla"
    );
    public static final List<String> DEFAULT_SURNAMES = List.of(
            "Blackwood",
            "Hollis",
            "Marrow",
            "Vane",
            "Corwin",
            "Drummond",
            "Ashby",
            "Pell",
            "Sorrow",
            "Cutter"
    );
    public static final List<String> DEFAULT_PORTS = List.of(
            "Port Nassau",
            "Kingsmouth",
            "Greywater",
            "Baytown",
            "Saltford",
            "Marrowgate"
    );
    public static final List<String> DEFAULT_CARGO = List.of(
            "salted fish",
            "rum barrels",
            "bolts of cloth",
            "spice crates",
            "iron nails",
            "sugar cane",
            "coffee beans",
            "tobacco leaves"
    );
    public static final List<String> DEFAULT_LAST_LOG_ENTRIES = List.of(
            "The storm took the mast. God help us.",
            "Water in the hold. We cannot pump fast enough.",
            "The crew is quiet tonight. Too quiet.",
            "Land was close. We did not reach it.",
            "The %s will not answer the helm.",
            "We should never have sailed."
    );
    public static final List<String> DEFAULT_CAP_COLORS = List.of(
            "#6B4226",
            "#4C6B3A",
            "#8A2E2E",
            "#3A5C6B",
            "#6B5E3A",
            "#5A3A6B",
            "#2E5C4A",
            "#6B3A4E"
    );
    public static final int DEFAULT_CREW_SIZE_MIN = 3;
    public static final int DEFAULT_CREW_SIZE_MAX = 6;
    public static final double DEFAULT_HAT_CHANCE = 0.1;

    public static final int DEFAULT_LEASH_RADIUS = 16;

    public int respawnCooldownTicks = 6000;
    public double hatChance = DEFAULT_HAT_CHANCE;
    public int activationRange = 48;
    public int spawnRange = 128;
    public int leashRadius = DEFAULT_LEASH_RADIUS;

    public String shipNamePrefix = DEFAULT_SHIP_NAME_PREFIX;
    public List<String> adjectives = new ArrayList<>(DEFAULT_ADJECTIVES);
    public List<String> nouns = new ArrayList<>(DEFAULT_NOUNS);
    public List<String> crewFirstNames = new ArrayList<>(DEFAULT_CREW_FIRST_NAMES);
    public List<String> surnames = new ArrayList<>(DEFAULT_SURNAMES);
    public List<String> ports = new ArrayList<>(DEFAULT_PORTS);
    public List<String> cargo = new ArrayList<>(DEFAULT_CARGO);
    public List<String> lastLogEntries = new ArrayList<>(DEFAULT_LAST_LOG_ENTRIES);
    public List<String> capColors = new ArrayList<>(DEFAULT_CAP_COLORS);
    public int crewSizeMin = DEFAULT_CREW_SIZE_MIN;
    public int crewSizeMax = DEFAULT_CREW_SIZE_MAX;

    private static GhostCrewsConfig instance = new GhostCrewsConfig();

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

                if (loaded != null) {
                    instance = loaded;
                }
            }
        } catch (IOException | JsonSyntaxException e) {
            GhostCrews.LOGGER.error("Could not read {}, using defaults", file, e);
            parseFailed = true;
        }
        instance.respawnCooldownTicks = Math.max(0, instance.respawnCooldownTicks);

        if (!Double.isFinite(instance.hatChance)) {
            instance.hatChance = DEFAULT_HAT_CHANCE;
        }

        instance.hatChance = MathHelper.clamp(instance.hatChance, 0.0, 1.0);
        instance.activationRange = MathHelper.clamp(instance.activationRange, 16, 128);
        instance.spawnRange = MathHelper.clamp(instance.spawnRange, 48, 256);
        instance.leashRadius = MathHelper.clamp(instance.leashRadius, 8, 48);
        instance.shipNamePrefix = sanitizeString(instance.shipNamePrefix, DEFAULT_SHIP_NAME_PREFIX);
        instance.adjectives = sanitizeList(instance.adjectives, DEFAULT_ADJECTIVES);
        instance.nouns = sanitizeList(instance.nouns, DEFAULT_NOUNS);
        instance.crewFirstNames = sanitizeList(instance.crewFirstNames, DEFAULT_CREW_FIRST_NAMES);
        instance.surnames = sanitizeList(instance.surnames, DEFAULT_SURNAMES);
        instance.ports = sanitizeList(instance.ports, DEFAULT_PORTS);
        instance.cargo = sanitizeList(instance.cargo, DEFAULT_CARGO);
        instance.lastLogEntries = sanitizeList(instance.lastLogEntries, DEFAULT_LAST_LOG_ENTRIES);
        instance.capColors = sanitizeColors(instance.capColors, DEFAULT_CAP_COLORS);
        instance.crewSizeMin = MathHelper.clamp(instance.crewSizeMin, 1, 16);
        instance.crewSizeMax = MathHelper.clamp(instance.crewSizeMax, 1, 16);

        if (instance.crewSizeMin > instance.crewSizeMax) {
            int swap = instance.crewSizeMin;
            instance.crewSizeMin = instance.crewSizeMax;
            instance.crewSizeMax = swap;
        }

        if (!parseFailed) {
            save();
        }
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(instance));
        } catch (IOException | RuntimeException e) {
            GhostCrews.LOGGER.error("Could not write {}", file(), e);
        }
    }

    @Nullable
    public static Integer parseColor(@Nullable String value) {
        if (value == null) {
            return null;
        }

        String hex = value.startsWith("#") ? value.substring(1) : value;

        if (hex.length() != 6) {
            return null;
        }

        try {
            return Integer.parseInt(hex, 16);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static int parseColorOrDefault(String value) {
        Integer parsed = parseColor(value);
        return parsed != null ? parsed : parseColor(DEFAULT_CAP_COLORS.get(0));
    }

    private static String sanitizeString(@Nullable String value, String fallback) {
        return value != null && !value.isBlank() ? value : fallback;
    }

    private static List<String> sanitizeList(@Nullable List<String> values, List<String> fallback) {
        if (values == null) {
            return new ArrayList<>(fallback);
        }

        List<String> cleaned = new ArrayList<>();
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                cleaned.add(value);
            }
        }
        return cleaned.isEmpty() ? new ArrayList<>(fallback) : cleaned;
    }

    private static List<String> sanitizeColors(@Nullable List<String> values, List<String> fallback) {
        if (values == null) {
            return new ArrayList<>(fallback);
        }

        List<String> cleaned = new ArrayList<>();
        for (String value : values) {
            if (parseColor(value) != null) {
                cleaned.add(value);
            }
        }
        return cleaned.isEmpty() ? new ArrayList<>(fallback) : cleaned;
    }
}
