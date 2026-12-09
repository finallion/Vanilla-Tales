package com.lion.wayfarerslandmarks.hud;

import com.lion.wayfarerslandmarks.network.Hint;
import com.lion.wayfarerslandmarks.network.HintType;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/// The short word an intro icon shows next to its count, for example "3 traps".
public final class HintWords {
    private HintWords() {}

    public static MutableComponent forCount(Hint hint) {
        String key = "wayfarers_landmarks.hint.count." + hint.type().name().toLowerCase(Locale.ROOT);

        if (hint.count() == 1) {
            return Component.translatableWithFallback(key + ".one", singularFallback(hint.type()), hint.count());
        }

        return Component.translatableWithFallback(key, fallback(hint.type()), hint.count());
    }

    private static String singularFallback(HintType type) {
        return switch (type) {
            case TRAPS -> "%s trap";
            case SPAWNERS -> "%s spawner";
            case MONSTERS -> "%s monster kind";
            case ARCHAEOLOGY -> "%s dig spot";
            default -> fallback(type);
        };
    }

    private static String fallback(HintType type) {
        return switch (type) {
            case LOOT -> "%s loot";
            case LOOTED -> "%s looted";
            case TRAPS -> "%s traps";
            case SPAWNERS -> "%s spawners";
            case BIOME -> "%s";
            case MONSTERS -> "%s monster kinds";
            case REDSTONE -> "%s redstone";
            case HIDDEN_CONTAINERS -> "%s hidden";
            case ARCHAEOLOGY -> "%s dig spots";
        };
    }
}
