package com.lion.wayfarerslandmarks.integration;

import com.lion.wayfarerslandmarks.WayfarersLandmarks;
import com.lion.wayfarerslandmarks.platform.ModPresence;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.world.gen.structure.Structure;

import java.lang.reflect.Method;

/// Uses reflection, so this mod has no compile-time dependency on Pacified Outposts.
public final class PacifiedOutpostsBridge {
    public static final TagKey<Structure> OUTPOSTS = TagKey.of(RegistryKeys.STRUCTURE, new Identifier("pacified_outposts", "outposts"));

    private static Boolean loaded;
    private static boolean reflectionFailed;
    private static Method isPacified;

    private PacifiedOutpostsBridge() {}

    public static boolean isPacified(ServerWorld world, long outpostKey) {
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
            isPacified = info.getMethod("isPacified", ServerWorld.class, long.class);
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
