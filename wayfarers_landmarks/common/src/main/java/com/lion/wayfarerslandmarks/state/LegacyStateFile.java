package com.lion.wayfarerslandmarks.state;

import com.lion.wayfarerslandmarks.WayfarersLandmarks;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.SavedDataStorage;

/// Reads the state file from the flat data folder when the namespaced file is missing.
final class LegacyStateFile {
    private static final Set<SavedDataStorage> CHECKED = Collections.newSetFromMap(new WeakHashMap<>());

    private LegacyStateFile() {}

    static <T extends SavedData> T getOrCreate(ServerLevel level, SavedDataType<T> type, String legacyName) {
        T state = find(level, type, legacyName);
        return state != null ? state : level.getDataStorage().computeIfAbsent(type);
    }

    static <T extends SavedData> T find(ServerLevel level, SavedDataType<T> type, String legacyName) {
        SavedDataStorage storage = level.getDataStorage();
        T state = storage.get(type);

        if (state != null || !CHECKED.add(storage)) {
            return state;
        }

        T legacy = read(level, type, legacyName);

        if (legacy != null) {
            storage.set(type, legacy);
        }

        return legacy;
    }

    private static <T extends SavedData> T read(ServerLevel level, SavedDataType<T> type, String legacyName) {
        Path file = dataFolder(level).resolve(legacyName + ".dat");

        if (!Files.isRegularFile(file)) {
            return null;
        }

        try {
            CompoundTag root = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
            Tag data = root.get("data");

            if (data == null) {
                return null;
            }

            RegistryOps<Tag> ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            return type.codec().parse(ops, data).resultOrPartial(error -> WayfarersLandmarks.LOGGER.warn("Could not read {}: {}", file, error)).orElse(null);
        } catch (IOException | RuntimeException e) {
            WayfarersLandmarks.LOGGER.warn("Could not read {}", file, e);
            return null;
        }
    }

    private static Path dataFolder(ServerLevel level) {
        Path root = level.getServer().getWorldPath(LevelResource.ROOT);
        ResourceKey<Level> dimension = level.dimension();

        if (dimension == Level.OVERWORLD) {
            return root.resolve("data");
        }

        if (dimension == Level.NETHER) {
            return root.resolve("DIM-1").resolve("data");
        }

        if (dimension == Level.END) {
            return root.resolve("DIM1").resolve("data");
        }

        return root.resolve("dimensions")
                .resolve(dimension.identifier().getNamespace())
                .resolve(dimension.identifier().getPath())
                .resolve("data");
    }
}
