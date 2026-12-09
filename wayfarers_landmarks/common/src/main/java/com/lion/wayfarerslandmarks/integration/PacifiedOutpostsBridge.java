package com.lion.wayfarerslandmarks.integration;

import com.lion.wayfarerslandmarks.WayfarersLandmarks;
import com.lion.wayfarerslandmarks.platform.ModPresence;
import java.lang.reflect.Method;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.Structure;

/// Uses reflection, so this mod has no compile-time dependency on Pacified Outposts.
public final class PacifiedOutpostsBridge {
    public static final TagKey<Structure> OUTPOSTS = TagKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath("pacified_outposts", "outposts"));

    private static Boolean loaded;
    private static boolean reflectionFailed;
    private static Method isPacified;

    private PacifiedOutpostsBridge() {}

    public static boolean isPacified(ServerLevel world, long outpostKey) {
        if (!resolve()) {
            return false;
        }

        try {
            return Boolean.TRUE.equals(isPacified.invoke(null, world, outpostKey));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail(e);
            return false;
        }
    }

    private static boolean resolve() {
        if (reflectionFailed) {
            return false;
        }

        if (loaded == null) {
            loaded = ModPresence.isLoaded("pacified_outposts");
        }

        if (!loaded) {
            return false;
        }

        if (isPacified != null) {
            return true;
        }

        try {
            Class<?> info = Class.forName("com.lion.pacifiedoutposts.api.OutpostInfo");
            isPacified = info.getMethod("isPacified", ServerLevel.class, long.class);
            return true;
        } catch (ReflectiveOperationException | LinkageError e) {
            fail(e);
            return false;
        }
    }

    private static void fail(Throwable e) {
        WayfarersLandmarks.LOGGER.debug("Pacified Outposts lookup failed, outposts keep their monster hints", e);
        reflectionFailed = true;
    }
}
