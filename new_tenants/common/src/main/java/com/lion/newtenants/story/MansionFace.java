package com.lion.newtenants.story;

import com.lion.newtenants.site.SiteRecord;
import com.lion.newtenants.tenant.Interior;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.List;

/// Recolors the wool illager faces of the vanilla mansion templates into villager faces.
/// Face coordinates run along +x and +y from the origin in template space.
/// The face is symmetric, so a mirrored template keeps it.
final class MansionFace {
    private static final String[] ROWS_FROM_BOTTOM = {"SSSSS", "SSSSS", "WISIW", "BBBBB", "SSSSS", "SSSSS", "SSSSS"};
    private static final int NOSE_COLUMN = 2;
    private static final int NOSE_HEIGHT = 2;
    private static final List<Face> FACES = List.of(
            new Face("1x2_b5", new BlockPos(1, 1, 0), Direction.SOUTH),
            new Face("1x2_c_stairs", new BlockPos(1, 12, 0), Direction.SOUTH),
            new Face("1x2_d_stairs", new BlockPos(1, 12, 14), Direction.NORTH),
            new Face("2x2_a3", new BlockPos(5, 1, 8), Direction.NORTH)
    );

    private MansionFace() {}

    static void recolor(ServerLevel world, SiteRecord record, TemplateStructurePiece piece, String template) {
        for (Face face : FACES) {
            if (face.template().equals(template)) {
                recolor(world, record, piece, face);
            }
        }
    }

    private static void recolor(ServerLevel world, SiteRecord record, TemplateStructurePiece piece, Face face) {
        for (int row = 0; row < ROWS_FROM_BOTTOM.length; row++) {
            for (int column = 0; column < ROWS_FROM_BOTTOM[row].length(); column++) {
                Role role = role(ROWS_FROM_BOTTOM[row].charAt(column));
                swap(world, record, piece, face.origin().offset(column, row, 0), role);
            }
        }

        for (int row = 0; row < NOSE_HEIGHT; row++) {
            swap(world, record, piece, face.origin().offset(NOSE_COLUMN, row, 0).relative(face.out()), Role.NOSE);
        }
    }

    private static void swap(
            ServerLevel world,
            SiteRecord record,
            TemplateStructurePiece piece,
            BlockPos local,
            Role role
    ) {
        if (role.illager == role.villager) {
            return;
        }

        BlockPos pos = StructureTemplate.calculateRelativePosition(piece.placeSettings(), local).offset(piece.templatePosition());

        if (Interior.isLoaded(world, pos) && world.getBlockState(pos).is(role.illager)) {
            record.changes.set(world, pos, role.villager.defaultBlockState());
        }
    }

    private static Role role(char symbol) {
        return switch (symbol) {
            case 'B' -> Role.BROW;
            case 'W' -> Role.EYE;
            case 'I' -> Role.IRIS;
            default -> Role.SKIN;
        };
    }

    private enum Role {
        SKIN(Blocks.WOOL.lightGray(), Blocks.DYED_TERRACOTTA.white()),
        BROW(Blocks.WOOL.gray(), Blocks.WOOL.black()),
        EYE(Blocks.WOOL.white(), Blocks.WOOL.white()),
        IRIS(Blocks.WOOL.green(), Blocks.WOOL.green()),
        NOSE(Blocks.WOOL.black(), Blocks.TERRACOTTA);

        private final Block illager;
        private final Block villager;

        Role(Block illager, Block villager) {
            this.illager = illager;
            this.villager = villager;
        }
    }

    private record Face(String template, BlockPos origin, Direction out) {}
}
