package com.lion.wayfarerslandmarks.integration;

import com.lion.wayfarerslandmarks.WayfarersLandmarks;
import com.lion.wayfarerslandmarks.platform.ModPresence;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.world.gen.structure.Structure;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;

/// Uses reflection, so this mod has no compile-time dependency on Ghost Crews.
public final class GhostCrewsBridge {
    public static final TagKey<Structure> WRECKS = TagKey.of(RegistryKeys.STRUCTURE, new Identifier("ghost_crews", "wrecks"));

    private static Boolean loaded;
    private static boolean reflectionFailed;
    private static boolean pacifiedLookupFailed;
    private static Method isPacified;

    private GhostCrewsBridge() {}

    public static boolean isLoaded() {
        if (loaded == null) {
            loaded = ModPresence.isLoaded("ghost_crews");
        }

        return loaded;
    }

    /// Prefers the name Ghost Crews stored on the wreck; an older Ghost Crews only offers the seed lookup.
    @Nullable
    public static String shipName(ServerWorld world, long key) {
        if (!isLoaded() || reflectionFailed) {
            return null;
        }

        try {
            Class<?> shipNamesClass = Class.forName("com.lion.ghostcrews.api.ShipNames");
            Object name;
            try {
                name = shipNamesClass.getMethod("shipName", ServerWorld.class, long.class).invoke(null, world, key);
            } catch (NoSuchMethodException e) {
                name = shipNamesClass.getMethod("shipName", long.class, long.class).invoke(null, world.getSeed(), key);
            }
            return name instanceof String text ? text : null;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            WayfarersLandmarks.LOGGER.debug("Ghost Crews ship name lookup failed, falling back to the structure name", e);
            reflectionFailed = true;
            return null;
        }
    }

    /// Without the pacified lookup the wreck stays manned.
    public static boolean isPacified(ServerWorld world, long key) {
        if (!isLoaded() || pacifiedLookupFailed) {
            return false;
        }

        try {
            if (isPacified == null) {
                Class<?> wreckInfo = Class.forName("com.lion.ghostcrews.api.WreckInfo");
                isPacified = wreckInfo.getMethod("isPacified", ServerWorld.class, long.class);
            }

            return Boolean.TRUE.equals(isPacified.invoke(null, world, key));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            WayfarersLandmarks.LOGGER.debug("Ghost Crews pacified lookup failed, wrecks keep their monster hints", e);
            pacifiedLookupFailed = true;
            return false;
        }
    }
}
