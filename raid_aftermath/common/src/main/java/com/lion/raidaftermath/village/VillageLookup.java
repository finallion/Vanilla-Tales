package com.lion.raidaftermath.village;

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

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

public final class VillageLookup {
    private VillageLookup() {}

    public static Optional<StructureStart> findStartByKey(ServerWorld world, BlockPos pos, long villageKey) {
        return startsInChunk(world, pos).stream()
            .filter(start -> villageKey(start) == villageKey)
            .findFirst();
    }

    public static Optional<StructureStart> findStart(ServerWorld world, BlockPos pos) {
        for (StructureStart start : startsInChunk(world, pos)) {
            if (pieceIndex(start, pos).isPresent()) {
                return Optional.of(start);
            }
        }
        return Optional.empty();
    }

    public static Optional<StructureStart> findStartAround(ServerWorld world, BlockPos pos) {
        for (StructureStart start : startsInChunk(world, pos)) {
            if (start.getBoundingBox().contains(pos)) {
                return Optional.of(start);
            }
        }
        return Optional.empty();
    }

    /// Village structure starts referenced by the position's chunk, without a piece containment test.
    public static List<StructureStart> startsInChunk(ServerWorld world, BlockPos pos) {
        if (world.getChunkManager().getWorldChunk(pos.getX() >> 4, pos.getZ() >> 4) == null) {
            return List.of();
        }

        Registry<Structure> registry = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE);
        Map<Structure, LongSet> references = world.getStructureAccessor().getStructureReferences(pos);
        for (Map.Entry<Structure, LongSet> entry : references.entrySet()) {
            if (!isVillageStructure(registry, entry.getKey())) {
                continue;
            }

            for (long startChunk : entry.getValue()) {
                if (world.getChunkManager().getWorldChunk(ChunkPos.getPackedX(startChunk), ChunkPos.getPackedZ(startChunk)) == null) {
                    return List.of();
                }
            }
        }
        return world.getStructureAccessor().getStructureStarts(new ChunkPos(pos), structure -> isVillageStructure(registry, structure));
    }

    private static boolean isVillageStructure(Registry<Structure> registry, Structure structure) {
        return registry.getEntry(registry.getRawId(structure)).map(entry -> entry.isIn(StructureTags.VILLAGE)).orElse(false);
    }

    /// Only jigsaw village pieces count as houses; another mod may append its own pieces to a start.
    public static OptionalInt pieceIndex(StructureStart start, BlockPos pos) {
        List<StructurePiece> pieces = start.getChildren();
        for (int i = 0; i < pieces.size(); i++) {
            StructurePiece piece = pieces.get(i);

            if (piece instanceof PoolStructurePiece && piece.getBoundingBox().contains(pos)) {
                return OptionalInt.of(i);
            }
        }
        return OptionalInt.empty();
    }

    public static long villageKey(StructureStart start) {
        return start.getPos().toLong();
    }
}
