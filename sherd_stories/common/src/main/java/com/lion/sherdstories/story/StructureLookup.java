package com.lion.sherdstories.story;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.StructureStart;

public final class StructureLookup {
    /// Vanilla builds the desert temple basement below the piece box.
    private static final int DESERT_BASEMENT_DEPTH = 4;

    private StructureLookup() {}

    public record Result(Identifier id, BlockPos start) {}

    private record Candidate(Identifier id, StructureStart start, boolean pieceHit) {}

    @Nullable
    public static Result find(ServerLevel world, BlockPos pos) {
        StructureManager accessor = world.structureManager();
        Registry<Structure> registry = world.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        ChunkPos chunkPos = ChunkPos.containing(pos);

        List<Candidate> candidates = new ArrayList<>();
        for (Structure structure : accessor.getAllStructuresAt(pos).keySet()) {
            Identifier id = registry.getKey(structure);

            if (id == null) {
                continue;
            }

            for (StructureStart start : accessor.startsForStructure(chunkPos.x(), chunkPos.z(), structure)) {
                if (!start.isValid()) {
                    continue;
                }

                boolean pieceHit = accessor.structureHasPieceAt(pos, start);

                if (pieceHit || belowAPiece(start, pos)) {
                    candidates.add(new Candidate(id, start, pieceHit));
                }
            }
        }

        if (candidates.isEmpty()) {
            return null;
        }

        candidates.sort(
            Comparator.comparing((Candidate c) -> !c.pieceHit()).thenComparing(c -> c.id().toString())
        );
        Candidate best = candidates.get(0);
        return new Result(best.id(), best.start().getChunkPos().getWorldPosition());
    }

    private static boolean belowAPiece(StructureStart start, BlockPos pos) {
        for (StructurePiece piece : start.getPieces()) {
            if (pieceBox(piece).isInside(pos)) {
                return true;
            }
        }
        return false;
    }

    private static BoundingBox pieceBox(StructurePiece piece) {
        BoundingBox box = piece.getBoundingBox();

        if (piece.getType() != StructurePieceType.DESERT_PYRAMID_PIECE) {
            return box;
        }

        return new BoundingBox(
                box.minX(),
                box.minY() - DESERT_BASEMENT_DEPTH,
                box.minZ(),
                box.maxX(),
                box.maxY(),
                box.maxZ()
        );
    }
}
