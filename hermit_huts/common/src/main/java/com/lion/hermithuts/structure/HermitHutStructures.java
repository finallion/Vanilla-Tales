package com.lion.hermithuts.structure;

import com.lion.hermithuts.HermitHuts;
import net.minecraft.structure.StructurePieceType;
import net.minecraft.util.Identifier;
import net.minecraft.world.gen.structure.StructureType;

public final class HermitHutStructures {
    public static final Identifier STRUCTURE_ID = new Identifier(HermitHuts.MOD_ID, "hermit_hut");
    public static final Identifier PIECE_ID = new Identifier(HermitHuts.MOD_ID, "hermit_hut_piece");

    public static final StructureType<HermitHutStructure> STRUCTURE_TYPE = () -> HermitHutStructure.CODEC;
    public static final StructurePieceType PIECE_TYPE = (StructurePieceType.Simple) HermitHutPiece::new;

    private HermitHutStructures() {}
}
