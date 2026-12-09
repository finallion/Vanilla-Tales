package com.lion.pacifiedoutposts.outpost;

import java.util.List;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.jetbrains.annotations.Nullable;

public record Outpost(long key, BoundingBox box, @Nullable StructurePiece towerPiece) {
    public static Outpost of(StructureStart start) {
        long key = start.getChunkPos().pack();
        return new Outpost(key, start.getBoundingBox(), tallestPiece(start));
    }

    @Nullable
    public BoundingBox tower() {
        return towerPiece == null ? null : towerPiece.getBoundingBox();
    }

    @Nullable
    private static StructurePiece tallestPiece(StructureStart start) {
        List<StructurePiece> pieces = start.getPieces();
        // Skip the start piece. The base plate template is taller than the tower.
        List<StructurePiece> candidates = pieces.size() > 1 ? pieces.subList(1, pieces.size()) : pieces;
        StructurePiece tallest = null;
        for (StructurePiece piece : candidates) {
            if (tallest == null || piece.getBoundingBox().getYSpan() > tallest.getBoundingBox().getYSpan()) {
                tallest = piece;
            }
        }
        return tallest;
    }
}
