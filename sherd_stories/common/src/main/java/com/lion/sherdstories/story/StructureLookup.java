package com.lion.sherdstories.story;

import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructurePieceType;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.structure.Structure;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class StructureLookup {
    /// Vanilla builds the desert temple basement below the piece box.
    private static final int DESERT_BASEMENT_DEPTH = 4;

    private StructureLookup() {}

    public record Result(Identifier id, BlockPos start) {}

    private record Candidate(Identifier id, StructureStart start, boolean pieceHit) {}

    @Nullable
    public static Result find(ServerWorld world, BlockPos pos) {
        StructureAccessor accessor = world.getStructureAccessor();
        Registry<Structure> registry = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE);
        ChunkSectionPos sectionPos = ChunkSectionPos.from(pos);

        List<Candidate> candidates = new ArrayList<>();
        for (Structure structure : accessor.getStructureReferences(pos).keySet()) {
            Identifier id = registry.getId(structure);

            if (id == null) {
                continue;
            }

            for (StructureStart start : accessor.getStructureStarts(sectionPos, structure)) {
                if (!start.hasChildren()) {
                    continue;
                }

                boolean pieceHit = accessor.structureContains(pos, start);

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
        return new Result(best.id(), best.start().getPos().getStartPos());
    }

    private static boolean belowAPiece(StructureStart start, BlockPos pos) {
        for (StructurePiece piece : start.getChildren()) {
            if (pieceBox(piece).contains(pos)) {
                return true;
            }
        }
        return false;
    }

    private static BlockBox pieceBox(StructurePiece piece) {
        BlockBox box = piece.getBoundingBox();

        if (piece.getType() != StructurePieceType.DESERT_TEMPLE) {
            return box;
        }

        return new BlockBox(
                box.getMinX(),
                box.getMinY() - DESERT_BASEMENT_DEPTH,
                box.getMinZ(),
                box.getMaxX(),
                box.getMaxY(),
                box.getMaxZ()
        );
    }
}
