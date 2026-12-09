package com.lion.raidaftermath.village;

import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

public final class VillageLookup {
    private VillageLookup() {}

    public static Optional<StructureStart> findStartByKey(ServerLevel world, BlockPos pos, long villageKey) {
        return startsInChunk(world, pos).stream()
            .filter(start -> villageKey(start) == villageKey)
            .findFirst();
    }

    public static Optional<StructureStart> findStart(ServerLevel world, BlockPos pos) {
        for (StructureStart start : startsInChunk(world, pos)) {
            if (pieceIndex(start, pos).isPresent()) {
                return Optional.of(start);
            }
        }
        return Optional.empty();
    }

    public static Optional<StructureStart> findStartAround(ServerLevel world, BlockPos pos) {
        for (StructureStart start : startsInChunk(world, pos)) {
            if (start.getBoundingBox().isInside(pos)) {
                return Optional.of(start);
            }
        }
        return Optional.empty();
    }

    /// Village structure starts referenced by the position's chunk, without a piece containment test.
    public static List<StructureStart> startsInChunk(ServerLevel world, BlockPos pos) {
        if (world.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) {
            return List.of();
        }

        Registry<Structure> registry = world.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        Map<Structure, LongSet> references = world.structureManager().getAllStructuresAt(pos);
        for (Map.Entry<Structure, LongSet> entry : references.entrySet()) {
            if (!isVillageStructure(registry, entry.getKey())) {
                continue;
            }

            for (long startChunk : entry.getValue()) {
                if (world.getChunkSource().getChunkNow(ChunkPos.getX(startChunk), ChunkPos.getZ(startChunk)) == null) {
                    return List.of();
                }
            }
        }
        return world.structureManager().startsForStructure(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()), structure -> isVillageStructure(registry, structure));
    }

    private static boolean isVillageStructure(Registry<Structure> registry, Structure structure) {
        return registry.get(registry.getId(structure)).map(entry -> entry.is(StructureTags.VILLAGE)).orElse(false);
    }

    /// Only jigsaw village pieces count as houses; another mod may append its own pieces to a start.
    public static OptionalInt pieceIndex(StructureStart start, BlockPos pos) {
        List<StructurePiece> pieces = start.getPieces();
        for (int i = 0; i < pieces.size(); i++) {
            StructurePiece piece = pieces.get(i);

            if (piece instanceof PoolElementStructurePiece && piece.getBoundingBox().isInside(pos)) {
                return OptionalInt.of(i);
            }
        }
        return OptionalInt.empty();
    }

    public static long villageKey(StructureStart start) {
        return start.getChunkPos().pack();
    }
}
