package com.lion.wayfarerslandmarks.structure;

import com.lion.wayfarerslandmarks.util.ReadableNames;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;

public final class StructureNames {
    private static final Map<String, String> VANILLA_FALLBACKS = Map.ofEntries(
            Map.entry("ancient_city", "Ancient City"),
            Map.entry("bastion_remnant", "Bastion Remnant"),
            Map.entry("desert_pyramid", "Desert Pyramid"),
            Map.entry("desert_well", "Desert Well"),
            Map.entry("end_city", "End City"),
            Map.entry("fortress", "Nether Fortress"),
            Map.entry("igloo", "Igloo"),
            Map.entry("jungle_pyramid", "Jungle Temple"),
            Map.entry("mansion", "Woodland Mansion"),
            Map.entry("mineshaft", "Mineshaft"),
            Map.entry("mineshaft_mesa", "Badlands Mineshaft"),
            Map.entry("monument", "Ocean Monument"),
            Map.entry("ocean_ruin_cold", "Ocean Ruins"),
            Map.entry("ocean_ruin_warm", "Ocean Ruins"),
            Map.entry("pillager_outpost", "Pillager Outpost"),
            Map.entry("ruined_portal", "Ruined Portal"),
            Map.entry("ruined_portal_desert", "Ruined Portal"),
            Map.entry("ruined_portal_jungle", "Ruined Portal"),
            Map.entry("ruined_portal_swamp", "Ruined Portal"),
            Map.entry("ruined_portal_mountain", "Ruined Portal"),
            Map.entry("ruined_portal_ocean", "Ruined Portal"),
            Map.entry("ruined_portal_nether", "Ruined Portal"),
            Map.entry("shipwreck", "Shipwreck"),
            Map.entry("shipwreck_beached", "Shipwreck"),
            Map.entry("stronghold", "Stronghold"),
            Map.entry("swamp_hut", "Witch Hut"),
            Map.entry("trail_ruins", "Trail Ruins"),
            Map.entry("village_desert", "Desert Village"),
            Map.entry("village_plains", "Village"),
            Map.entry("village_savanna", "Savanna Village"),
            Map.entry("village_snowy", "Snowy Village"),
            Map.entry("village_taiga", "Taiga Village")
    );

    private StructureNames() {}

    public static MutableComponent titleFor(Identifier structureId) {
        String fallback = structureId.getNamespace().equals("minecraft")
                ? VANILLA_FALLBACKS.getOrDefault(structureId.getPath(), ReadableNames.titleCase(structureId.getPath()))
                : ReadableNames.structureTitleCase(structureId.getPath());
        String key = "wayfarers_landmarks.structure." + structureId.getNamespace() + "." + structureId.getPath();
        return Component.translatableWithFallback(key, fallback);
    }
}
