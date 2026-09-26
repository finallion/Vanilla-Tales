package com.lion.wayfarerslandmarks.integration;

import com.lion.wayfarerslandmarks.WayfarersLandmarks;
import com.lion.wayfarerslandmarks.platform.ModPresence;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.util.Identifier;
import net.minecraft.world.gen.structure.Structure;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;

/// Uses reflection, so this mod has no compile-time dependency on Ghost Crews.
public final class GhostCrewsBridge {
    public static final TagKey<Structure> WRECKS = TagKey.of(RegistryKeys.STRUCTURE, new Identifier("ghost_crews", "wrecks"));

    private static Boolean loaded;
    private static boolean reflectionFailed;

    private GhostCrewsBridge() {}

    public static boolean isLoaded() {
        if (loaded == null) loaded = ModPresence.isLoaded("ghost_crews");
        return loaded;
    }

    @Nullable
    public static String shipName(long seed, long key) {
        if (!isLoaded() || reflectionFailed) return null;
        try {
            Class<?> namingClass = Class.forName("com.lion.ghostcrews.wreck.WreckNaming");
            Method generate = namingClass.getMethod("generate", long.class, long.class);
            Object identity = generate.invoke(null, seed, key);
            Method shipName = identity.getClass().getMethod("shipName");
            Object name = shipName.invoke(identity);
            return name instanceof String text ? text : null;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            WayfarersLandmarks.LOGGER.debug("Ghost Crews ship name lookup failed, falling back to the structure name", e);
            reflectionFailed = true;
            return null;
        }
    }
}
