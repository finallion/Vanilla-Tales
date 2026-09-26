package com.lion.wayfarerslandmarks.hud;

import com.lion.wayfarerslandmarks.config.HudConfig;
import com.lion.wayfarerslandmarks.network.HintType;

public final class HudToggles {
    private HudToggles() {}

    public static boolean enabled(HudConfig config, HintType type) {
        return switch (type) {
            case LOOT -> config.showLoot;
            case LOOTED -> config.showLooted;
            case TRAPS -> config.showTraps;
            case SPAWNERS -> config.showSpawners;
            case BIOME -> config.showBiome;
            case MONSTERS -> config.showMonsters;
            case REDSTONE -> config.showRedstone;
            case HIDDEN_CONTAINERS -> config.showHiddenContainers;
            case ARCHAEOLOGY -> config.showArchaeology;
        };
    }
}
