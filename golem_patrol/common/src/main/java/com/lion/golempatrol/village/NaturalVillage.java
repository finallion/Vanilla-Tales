package com.lion.golempatrol.village;

import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.StructureTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.gen.structure.Structure;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/// Whether a position sits inside a naturally generated village structure, resolved from loaded chunks only.
public final class NaturalVillage {
    private NaturalVillage() {}

    public static boolean isInside(ServerWorld world, BlockPos pos) {
        return findStart(world, pos) != null;
    }

    /// The chunk key of the village structure instance a position sits in, or null outside any village.
    /// Two positions with the same key belong to the same village, even near another village's hull.
    @Nullable
    public static ChunkPos villageId(ServerWorld world, BlockPos pos) {
        StructureStart start = findStart(world, pos);
        return start != null ? start.getPos() : null;
    }

    @Nullable
    private static StructureStart findStart(ServerWorld world, BlockPos pos) {
        if (!world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) return null;
        Registry<Structure> registry = world.getRegistryManager().get(RegistryKeys.STRUCTURE);
        Map<Structure, LongSet> references = world.getStructureAccessor().getStructureReferences(pos);
        for (Map.Entry<Structure, LongSet> entry : references.entrySet()) {
            if (!isVillage(registry, entry.getKey())) continue;
            for (long startChunk : entry.getValue()) {
                if (!world.isChunkLoaded(ChunkPos.getPackedX(startChunk), ChunkPos.getPackedZ(startChunk))) return null;
            }
        }
        List<StructureStart> starts = world.getStructureAccessor()
            .getStructureStarts(new ChunkPos(pos), structure -> isVillage(registry, structure));
        for (StructureStart start : starts) {
            for (StructurePiece piece : start.getChildren()) {
                if (piece instanceof PoolStructurePiece && piece.getBoundingBox().contains(pos)) return start;
            }
        }
        return null;
    }

    private static boolean isVillage(Registry<Structure> registry, Structure structure) {
        return registry.getEntry(registry.getRawId(structure)).map(entry -> entry.isIn(StructureTags.VILLAGE)).orElse(false);
    }
}
