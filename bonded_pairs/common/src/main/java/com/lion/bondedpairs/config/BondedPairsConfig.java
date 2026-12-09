package com.lion.bondedpairs.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.lion.bondedpairs.BondNames;
import com.lion.bondedpairs.BondedPairs;
import com.lion.bondedpairs.platform.ConfigDirectory;
import net.minecraft.util.math.MathHelper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class BondedPairsConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final double DEFAULT_BOND_CHANCE = 0.05;
    private static final double DEFAULT_PARTNER_SHARE = 0.5;
    private static final int MAX_VENGEANCE_SECONDS = 3600;
    private static BondedPairsConfig instance = new BondedPairsConfig();

    public double bondChance = DEFAULT_BOND_CHANCE;
    public double partnerShare = DEFAULT_PARTNER_SHARE;
    public int vengeanceSeconds = 120;
    public boolean threadParticles = true;
    public List<String> names = new ArrayList<>(BondNames.DEFAULT_NAMES);

    public static BondedPairsConfig get() {
        return instance;
    }

    private static Path file() {
        return ConfigDirectory.get().resolve(BondedPairs.MOD_ID + ".json");
    }

    public static void load() {
        Path file = file();
        boolean parseFailed = false;
        try {
            if (Files.exists(file)) {
                BondedPairsConfig loaded = GSON.fromJson(Files.readString(file), BondedPairsConfig.class);

                if (loaded != null) {
                    instance = loaded;
                }
            }
        } catch (IOException | JsonSyntaxException e) {
            BondedPairs.LOGGER.error("Could not read {}, using defaults", file, e);
            parseFailed = true;
        }

        if (!Double.isFinite(instance.bondChance)) {
            instance.bondChance = DEFAULT_BOND_CHANCE;
        }

        if (!Double.isFinite(instance.partnerShare)) {
            instance.partnerShare = DEFAULT_PARTNER_SHARE;
        }

        instance.bondChance = MathHelper.clamp(instance.bondChance, 0.0, 1.0);
        instance.partnerShare = MathHelper.clamp(instance.partnerShare, 0.0, 1.0);
        instance.vengeanceSeconds = MathHelper.clamp(instance.vengeanceSeconds, 0, MAX_VENGEANCE_SECONDS);
        List<String> names = instance.names == null ? List.of() : instance.names.stream()
                .filter(name -> name != null && !name.isBlank()).map(String::trim).toList();
        instance.names = new ArrayList<>(names.isEmpty() ? BondNames.DEFAULT_NAMES : names);

        if (!parseFailed) {
            save();
        }
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(instance));
        } catch (IOException | RuntimeException e) {
            BondedPairs.LOGGER.error("Could not write {}", file(), e);
        }
    }
}
