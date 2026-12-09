package com.lion.pacifiedoutposts.outpost;

import java.util.List;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.ChunkPos;
import org.jetbrains.annotations.Nullable;

public record Outpost(long key, BlockBox box, @Nullable StructurePiece towerPiece) {
    public static Outpost of(StructureStart start) {
        long key = ChunkPos.toLong(start.getPos().x, start.getPos().z);
        return new Outpost(key, start.getBoundingBox(), tallestPiece(start));
    }

    @Nullable
    public BlockBox tower() {
        return towerPiece == null ? null : towerPiece.getBoundingBox();
    }

    @Nullable
    private static StructurePiece tallestPiece(StructureStart start) {
        List<StructurePiece> pieces = start.getChildren();
        // Skip the start piece. The base plate template is taller than the tower.
        List<StructurePiece> candidates = pieces.size() > 1 ? pieces.subList(1, pieces.size()) : pieces;
        StructurePiece tallest = null;
        for (StructurePiece piece : candidates) {
            if (tallest == null || piece.getBoundingBox().getBlockCountY() > tallest.getBoundingBox().getBlockCountY()) {
                tallest = piece;
            }
        }
        return tallest;
    }
}
