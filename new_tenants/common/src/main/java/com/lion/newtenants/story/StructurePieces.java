package com.lion.newtenants.story;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.IntPredicate;

final class StructurePieces {
    private StructurePieces() {}

    /// Rotates a cell like vanilla StructurePiece.getWorldPos. A piece without a facing uses the south transform.
    static BlockPos local(StructurePiece piece, int x, int y, int z) {
        BoundingBox box = piece.getBoundingBox();
        Direction facing = piece.getOrientation() == null ? Direction.SOUTH : piece.getOrientation();
        int worldX = switch (facing) {
            case WEST -> box.maxX() - z;
            case EAST -> box.minX() + z;
            default -> box.minX() + x;
        };
        int worldZ = switch (facing) {
            case NORTH -> box.maxZ() - z;
            case WEST, EAST -> box.minZ() + x;
            default -> box.minZ() + z;
        };
        return new BlockPos(worldX, box.minY() + y, worldZ);
    }

    @Nullable
    static BoundingBox largest(StructureStart start) {
        int found = largestIndex(start, index -> true);
        return found < 0 ? null : start.getPieces().get(found).getBoundingBox();
    }

    /// Returns -1 when no piece passes. The first piece wins a tie.
    static int largestIndex(StructureStart start, IntPredicate included) {
        List<StructurePiece> pieces = start.getPieces();
        int largest = -1;
        long volume = -1;
        for (int i = 0; i < pieces.size(); i++) {
            long size = volume(pieces.get(i).getBoundingBox());

            if (included.test(i) && size > volume) {
                largest = i;
                volume = size;
            }
        }
        return largest;
    }

    static List<BoundingBox> boxes(StructureStart start) {
        return start.getPieces()
                .stream()
                .map(StructurePiece::getBoundingBox)
                .toList();
    }

    @Nullable
    static BoundingBox firstOf(StructureStart start, StructurePieceType type) {
        return start.getPieces()
                .stream()
                .filter(piece -> piece.getType() == type)
                .map(StructurePiece::getBoundingBox)
                .findFirst()
                .orElse(null);
    }

    private static long volume(BoundingBox box) {
        return (long) box.getXSpan() * box.getYSpan() * box.getZSpan();
    }
}
