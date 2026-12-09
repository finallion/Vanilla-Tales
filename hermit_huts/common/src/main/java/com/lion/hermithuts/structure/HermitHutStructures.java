package com.lion.hermithuts.structure;

import com.lion.hermithuts.HermitHuts;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

public final class HermitHutStructures {
    public static final Identifier STRUCTURE_ID = Identifier.fromNamespaceAndPath(HermitHuts.MOD_ID, "hermit_hut");
    public static final Identifier PIECE_ID = Identifier.fromNamespaceAndPath(HermitHuts.MOD_ID, "hermit_hut_piece");

    public static final StructureType<HermitHutStructure> STRUCTURE_TYPE = () -> HermitHutStructure.CODEC;
    public static final StructurePieceType PIECE_TYPE = (StructurePieceType.ContextlessType) HermitHutPiece::new;

    private HermitHutStructures() {}
}
