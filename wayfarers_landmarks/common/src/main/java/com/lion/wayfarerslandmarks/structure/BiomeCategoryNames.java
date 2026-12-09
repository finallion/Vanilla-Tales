package com.lion.wayfarerslandmarks.structure;

import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public final class BiomeCategoryNames {
    private static final Map<String, String> FALLBACKS = Map.ofEntries(
            Map.entry("nether", "Nether"),
            Map.entry("the_end", "The End"),
            Map.entry("deep_ocean", "Deep Ocean"),
            Map.entry("ocean", "Ocean"),
            Map.entry("beach", "Beach"),
            Map.entry("river", "River"),
            Map.entry("badlands", "Badlands"),
            Map.entry("jungle", "Jungle"),
            Map.entry("taiga", "Taiga"),
            Map.entry("savanna", "Savanna"),
            Map.entry("forest", "Forest"),
            Map.entry("mountains", "Mountains"),
            Map.entry("hills", "Hills"),
            Map.entry("mushroom", "Mushroom Fields"),
            Map.entry("snowy", "Snowy Lands"),
            Map.entry("desert", "Desert"),
            Map.entry("swamp", "Swamp"),
            Map.entry("cherry", "Cherry Grove"),
            Map.entry("unknown", "Unknown")
    );

    private BiomeCategoryNames() {}

    /// The English display text for a category slug, unchanged for an unmapped modded biome's own readable text.
    public static String fallbackFor(String slug) {
        return FALLBACKS.getOrDefault(slug, slug);
    }

    public static MutableComponent titleFor(String slug) {
        String fallback = FALLBACKS.get(slug);

        if (fallback == null) {
            return Component.literal(slug);
        }

        return Component.translatableWithFallback("wayfarers_landmarks.biome_category." + slug, fallback);
    }
}
