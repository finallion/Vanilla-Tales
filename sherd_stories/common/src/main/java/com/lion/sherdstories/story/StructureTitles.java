package com.lion.sherdstories.story;

import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;

public final class StructureTitles {
    private static final Map<String, String> VANILLA_FALLBACKS = Map.of(
        "trail_ruins", "Trail Ruins",
        "ocean_ruin_cold", "Ocean Ruins",
        "ocean_ruin_warm", "Ocean Ruins",
        "desert_pyramid", "Desert Pyramid"
    );

    private StructureTitles() {}

    public static MutableComponent of(Identifier structureId) {
        String fallback = structureId.getNamespace().equals("minecraft")
            ? VANILLA_FALLBACKS.getOrDefault(structureId.getPath(), titleCase(structureId.getPath()))
            : titleCase(structureId.getPath());
        String key = "sherd_stories.structure." + structureId.getNamespace() + "." + structureId.getPath();
        return Component.translatableWithFallback(key, fallback);
    }

    private static String titleCase(String path) {
        StringBuilder name = new StringBuilder();
        for (String word : path.split("_")) {
            if (word.isEmpty()) {
                continue;
            }

            if (name.length() > 0) {
                name.append(' ');
            }

            name.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return name.toString();
    }
}
