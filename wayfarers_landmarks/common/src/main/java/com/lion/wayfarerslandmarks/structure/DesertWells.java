package com.lion.wayfarerslandmarks.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.Nullable;

/// Finds vanilla desert wells by their block shape. A desert well is a feature, so no structure start records it.
public final class DesertWells {
    public static final Identifier ID = Identifier.fromNamespaceAndPath("minecraft", "desert_well");
    private static final int SEARCH_HORIZONTAL = 6;
    private static final int SEARCH_BELOW = 6;
    private static final int SEARCH_ABOVE = 4;

    private DesertWells() {}

    /// The water block in the middle of a well near the player, or null.
    @Nullable
    public static BlockPos find(ServerLevel world, BlockPos player) {
        if (world.dimension() != Level.OVERWORLD) {
            return null;
        }

        if (!world.getBiome(player).is(BiomeTags.HAS_DESERT_PYRAMID)) {
            return null;
        }

        int reach = SEARCH_HORIZONTAL + 2;
        for (int dx = -reach; dx <= reach; dx += reach) {
            for (int dz = -reach; dz <= reach; dz += reach) {
                if (!isLoaded(world, player.offset(dx, 0, dz))) {
                    return null;
                }
            }
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dy = -SEARCH_BELOW; dy <= SEARCH_ABOVE; dy++) {
            for (int dx = -SEARCH_HORIZONTAL; dx <= SEARCH_HORIZONTAL; dx++) {
                for (int dz = -SEARCH_HORIZONTAL; dz <= SEARCH_HORIZONTAL; dz++) {
                    pos.set(player.getX() + dx, player.getY() + dy, player.getZ() + dz);

                    if (isWellCenter(world, pos)) {
                        return pos.immutable();
                    }
                }
            }
        }
        return null;
    }

    public static BoundingBox bounds(BlockPos center) {
        return new BoundingBox(
                center.getX() - 2,
                center.getY() - 2,
                center.getZ() - 2,
                center.getX() + 2,
                center.getY() + 4,
                center.getZ() + 2
        );
    }

    /// Checks the roof block first, since it rules out almost every other water block at once.
    private static boolean isWellCenter(ServerLevel world, BlockPos center) {
        if (!world.getBlockState(center.above(4)).is(Blocks.SANDSTONE)) {
            return false;
        }

        if (!world.getBlockState(center).is(Blocks.WATER)) {
            return false;
        }

        for (Direction direction : Direction.Plane.HORIZONTAL) {
            if (!world.getBlockState(center.relative(direction)).is(Blocks.WATER)) {
                return false;
            }
        }
        for (int y = 1; y <= 3; y++) {
            for (int dx = -1; dx <= 1; dx += 2) {
                for (int dz = -1; dz <= 1; dz += 2) {
                    if (!world.getBlockState(center.offset(dx, y, dz)).is(Blocks.SANDSTONE)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static boolean isLoaded(ServerLevel world, BlockPos pos) {
        return world.getChunkSource().getChunkNow(
                SectionPos.blockToSectionCoord(pos.getX()),
                SectionPos.blockToSectionCoord(pos.getZ())
        ) != null;
    }
}
