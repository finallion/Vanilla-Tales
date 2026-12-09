package com.lion.wayfarerslandmarks.integration;

import com.lion.wayfarerslandmarks.WayfarersLandmarks;
import com.lion.wayfarerslandmarks.platform.ModPresence;
import java.lang.reflect.Method;
import java.util.List;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;

/// Uses reflection, so this mod has no compile-time dependency on Occupied Villages.
public final class OccupiedVillagesBridge {
    private static Boolean loaded;
    private static boolean reflectionFailed;
    private static Method isOccupied;
    private static Method garrisonTypes;

    private OccupiedVillagesBridge() {}

    public static boolean isOccupied(ServerLevel world, long villageKey) {
        if (!resolve()) {
            return false;
        }

        try {
            return Boolean.TRUE.equals(isOccupied.invoke(null, world, villageKey));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail(e);
            return false;
        }
    }

    @SuppressWarnings("unchecked")
    public static List<Identifier> garrisonTypes(ServerLevel world, long villageKey) {
        if (!resolve()) {
            return List.of();
        }

        try {
            Object types = garrisonTypes.invoke(null, world, villageKey);
            return types instanceof List<?> list ? (List<Identifier>) list : List.of();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail(e);
            return List.of();
        }
    }

    private static boolean resolve() {
        if (reflectionFailed) {
            return false;
        }

        if (loaded == null) {
            loaded = ModPresence.isLoaded("occupied_villages");
        }

        if (!loaded) {
            return false;
        }

        if (isOccupied != null) {
            return true;
        }

        try {
            Class<?> info = Class.forName("com.lion.occupiedvillages.api.OccupationInfo");
            isOccupied = info.getMethod("isOccupied", ServerLevel.class, long.class);
            garrisonTypes = info.getMethod("garrisonTypes", ServerLevel.class, long.class);
            return true;
        } catch (ReflectiveOperationException | LinkageError e) {
            fail(e);
            return false;
        }
    }

    private static void fail(Throwable e) {
        WayfarersLandmarks.LOGGER.debug("Occupied Villages lookup failed, village titles stay plain", e);
        reflectionFailed = true;
    }
}
