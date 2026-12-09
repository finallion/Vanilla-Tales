package com.lion.newtenants.story;

import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructurePieceType;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.IntPredicate;

final class StructurePieces {
    private StructurePieces() {}

    /// Rotates a cell like vanilla StructurePiece.offsetPos. A piece without a facing uses the south transform.
    static BlockPos local(StructurePiece piece, int x, int y, int z) {
        BlockBox box = piece.getBoundingBox();
        Direction facing = piece.getFacing() == null ? Direction.SOUTH : piece.getFacing();
        int worldX = switch (facing) {
            case WEST -> box.getMaxX() - z;
            case EAST -> box.getMinX() + z;
            default -> box.getMinX() + x;
        };
        int worldZ = switch (facing) {
            case NORTH -> box.getMaxZ() - z;
            case WEST, EAST -> box.getMinZ() + x;
            default -> box.getMinZ() + z;
        };
        return new BlockPos(worldX, box.getMinY() + y, worldZ);
    }

    @Nullable
    static BlockBox largest(StructureStart start) {
        int found = largestIndex(start, index -> true);
        return found < 0 ? null : start.getChildren().get(found).getBoundingBox();
    }

    /// Returns -1 when no piece passes. The first piece wins a tie.
    static int largestIndex(StructureStart start, IntPredicate included) {
        List<StructurePiece> pieces = start.getChildren();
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

    static List<BlockBox> boxes(StructureStart start) {
        return start.getChildren()
                .stream()
                .map(StructurePiece::getBoundingBox)
                .toList();
    }

    @Nullable
    static BlockBox firstOf(StructureStart start, StructurePieceType type) {
        return start.getChildren()
                .stream()
                .filter(piece -> piece.getType() == type)
                .map(StructurePiece::getBoundingBox)
                .findFirst()
                .orElse(null);
    }

    private static long volume(BlockBox box) {
        return (long) box.getBlockCountX() * box.getBlockCountY() * box.getBlockCountZ();
    }
}
