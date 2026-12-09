package com.lion.creaturecatalogue.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.lion.creaturecatalogue.CreatureCatalogue;
import com.lion.creaturecatalogue.catalogue.CatalogueGroup;
import com.lion.creaturecatalogue.platform.ConfigDirectory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class CreatureCatalogueConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static CreatureCatalogueConfig instance = new CreatureCatalogueConfig();

    public boolean enabled = true;
    public boolean actionBar = true;
    public List<String> disabledGroups = new ArrayList<>();

    public static CreatureCatalogueConfig get() {
        return instance;
    }

    public boolean isGroupEnabled(CatalogueGroup group) {
        String path = (group.rare() ? "rare/" : "") + group.id();
        return disabledGroups == null || !disabledGroups.contains(path);
    }

    private static Path file() {
        return ConfigDirectory.get().resolve(CreatureCatalogue.MOD_ID + ".json");
    }

    public static void load() {
        Path file = file();
        boolean parseFailed = false;
        try {
            if (Files.exists(file)) {
                CreatureCatalogueConfig loaded = GSON.fromJson(Files.readString(file), CreatureCatalogueConfig.class);

                if (loaded != null) {
                    instance = loaded;
                }
            }
        } catch (IOException | JsonSyntaxException e) {
            CreatureCatalogue.LOGGER.error("Could not read {}, keeping defaults", file, e);
            parseFailed = true;
        }

        if (!parseFailed) {
            save();
        }
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(instance));
        } catch (IOException | RuntimeException e) {
            CreatureCatalogue.LOGGER.error("Could not write {}", file(), e);
        }
    }
}
