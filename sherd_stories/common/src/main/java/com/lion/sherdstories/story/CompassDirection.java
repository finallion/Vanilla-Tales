package com.lion.sherdstories.story;

import java.util.Locale;
import net.minecraft.network.chat.Component;

/// Absolute compass bearing and human-readable distance between two horizontal positions.
public final class CompassDirection {
    private static final String[] DIRECTIONS =
        {"north", "northeast", "east", "southeast", "south", "southwest", "west", "northwest"};

    private CompassDirection() {}

    public static Component bearing(double dx, double dz) {
        double degrees = Math.toDegrees(Math.atan2(dx, -dz));

        if (degrees < 0) {
            degrees += 360;
        }

        int index = (int) Math.round(degrees / 45.0) % DIRECTIONS.length;
        String id = DIRECTIONS[index];
        return Component.translatableWithFallback("sherd_stories.direction." + id, id);
    }

    public static String distance(double blocks) {
        long meters = Math.round(blocks);

        if (meters < 1000) {
            return meters + " m";
        }

        return String.format(Locale.ROOT, "%.1f km", meters / 1000.0);
    }
}
