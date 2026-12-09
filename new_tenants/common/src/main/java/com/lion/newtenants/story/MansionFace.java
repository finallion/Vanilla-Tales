package com.lion.newtenants.story;

import com.lion.newtenants.site.SiteRecord;
import com.lion.newtenants.tenant.Interior;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.SimpleStructurePiece;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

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

    static void recolor(ServerWorld world, SiteRecord record, SimpleStructurePiece piece, String template) {
        for (Face face : FACES) {
            if (face.template().equals(template)) {
                recolor(world, record, piece, face);
            }
        }
    }

    private static void recolor(ServerWorld world, SiteRecord record, SimpleStructurePiece piece, Face face) {
        for (int row = 0; row < ROWS_FROM_BOTTOM.length; row++) {
            for (int column = 0; column < ROWS_FROM_BOTTOM[row].length(); column++) {
                Role role = role(ROWS_FROM_BOTTOM[row].charAt(column));
                swap(world, record, piece, face.origin().add(column, row, 0), role);
            }
        }

        for (int row = 0; row < NOSE_HEIGHT; row++) {
            swap(world, record, piece, face.origin().add(NOSE_COLUMN, row, 0).offset(face.out()), Role.NOSE);
        }
    }

    private static void swap(
            ServerWorld world,
            SiteRecord record,
            SimpleStructurePiece piece,
            BlockPos local,
            Role role
    ) {
        if (role.illager == role.villager) {
            return;
        }

        BlockPos pos = StructureTemplate.transform(piece.getPlacementData(), local).add(piece.getPos());

        if (Interior.isLoaded(world, pos) && world.getBlockState(pos).isOf(role.illager)) {
            record.changes.set(world, pos, role.villager.getDefaultState());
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
        SKIN(Blocks.LIGHT_GRAY_WOOL, Blocks.WHITE_TERRACOTTA),
        BROW(Blocks.GRAY_WOOL, Blocks.BLACK_WOOL),
        EYE(Blocks.WHITE_WOOL, Blocks.WHITE_WOOL),
        IRIS(Blocks.GREEN_WOOL, Blocks.GREEN_WOOL),
        NOSE(Blocks.BLACK_WOOL, Blocks.TERRACOTTA);

        private final Block illager;
        private final Block villager;

        Role(Block illager, Block villager) {
            this.illager = illager;
            this.villager = villager;
        }
    }

    private record Face(String template, BlockPos origin, Direction out) {}
}
