package com.lion.golempatrol.village;

import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.StructureTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.gen.structure.Structure;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/// Finds the naturally generated village around a position, from loaded chunks only.
public final class NaturalVillage {
    private NaturalVillage() {}

    public static boolean isInside(ServerWorld world, BlockPos pos) {
        return villageId(world, pos) != null;
    }

    /// The start chunk of the village whose outer bounds hold the position's column, or null.
    @Nullable
    public static ChunkPos villageId(ServerWorld world, BlockPos pos) {
        StructureStart start = findStart(world, pos);
        return start == null ? null : start.getPos();
    }

    @Nullable
    public static BlockBox villageBox(ServerWorld world, BlockPos pos) {
        StructureStart start = findStart(world, pos);
        return start == null ? null : start.getBoundingBox();
    }

    @Nullable
    private static StructureStart findStart(ServerWorld world, BlockPos pos) {
        if (!world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) return null;
        Registry<Structure> registry = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE);
        Map<Structure, LongSet> references = world.getStructureAccessor().getStructureReferences(pos);
        for (Map.Entry<Structure, LongSet> entry : references.entrySet()) {
            if (!isVillage(registry, entry.getKey())) continue;
            for (long startChunk : entry.getValue()) {
                if (!world.isChunkLoaded(ChunkPos.getPackedX(startChunk), ChunkPos.getPackedZ(startChunk))) return null;
            }
        }
        for (StructureStart start : world.getStructureAccessor().getStructureStarts(new ChunkPos(pos), structure -> isVillage(registry, structure))) {
            BlockBox box = start.getBoundingBox();
            if (pos.getX() >= box.getMinX() && pos.getX() <= box.getMaxX()
                && pos.getZ() >= box.getMinZ() && pos.getZ() <= box.getMaxZ()) return start;
        }
        return null;
    }

    private static boolean isVillage(Registry<Structure> registry, Structure structure) {
        return registry.getEntry(structure).isIn(StructureTags.VILLAGE);
    }
}
