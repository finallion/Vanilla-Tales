package com.lion.wayfarerslandmarks.structure;

import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Direction;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/// Finds vanilla desert wells by their block shape. A desert well is a feature, so no structure start records it.
public final class DesertWells {
    public static final Identifier ID = new Identifier("minecraft", "desert_well");
    private static final int SEARCH_HORIZONTAL = 6;
    private static final int SEARCH_BELOW = 6;
    private static final int SEARCH_ABOVE = 4;

    private DesertWells() {}

    /// The water block in the middle of a well near the player, or null.
    @Nullable
    public static BlockPos find(ServerWorld world, BlockPos player) {
        if (world.getRegistryKey() != World.OVERWORLD) {
            return null;
        }

        if (!world.getBiome(player).isIn(BiomeTags.DESERT_PYRAMID_HAS_STRUCTURE)) {
            return null;
        }

        int reach = SEARCH_HORIZONTAL + 2;
        for (int dx = -reach; dx <= reach; dx += reach) {
            for (int dz = -reach; dz <= reach; dz += reach) {
                if (!isLoaded(world, player.add(dx, 0, dz))) {
                    return null;
                }
            }
        }
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int dy = -SEARCH_BELOW; dy <= SEARCH_ABOVE; dy++) {
            for (int dx = -SEARCH_HORIZONTAL; dx <= SEARCH_HORIZONTAL; dx++) {
                for (int dz = -SEARCH_HORIZONTAL; dz <= SEARCH_HORIZONTAL; dz++) {
                    pos.set(player.getX() + dx, player.getY() + dy, player.getZ() + dz);

                    if (isWellCenter(world, pos)) {
                        return pos.toImmutable();
                    }
                }
            }
        }
        return null;
    }

    public static BlockBox bounds(BlockPos center) {
        return new BlockBox(
                center.getX() - 2,
                center.getY() - 2,
                center.getZ() - 2,
                center.getX() + 2,
                center.getY() + 4,
                center.getZ() + 2
        );
    }

    /// Checks the roof block first, since it rules out almost every other water block at once.
    private static boolean isWellCenter(ServerWorld world, BlockPos center) {
        if (!world.getBlockState(center.up(4)).isOf(Blocks.SANDSTONE)) {
            return false;
        }

        if (!world.getBlockState(center).isOf(Blocks.WATER)) {
            return false;
        }

        for (Direction direction : Direction.Type.HORIZONTAL) {
            if (!world.getBlockState(center.offset(direction)).isOf(Blocks.WATER)) {
                return false;
            }
        }
        for (int y = 1; y <= 3; y++) {
            for (int dx = -1; dx <= 1; dx += 2) {
                for (int dz = -1; dz <= 1; dz += 2) {
                    if (!world.getBlockState(center.add(dx, y, dz)).isOf(Blocks.SANDSTONE)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static boolean isLoaded(ServerWorld world, BlockPos pos) {
        return world.getChunkManager().getWorldChunk(
                ChunkSectionPos.getSectionCoord(pos.getX()),
                ChunkSectionPos.getSectionCoord(pos.getZ())
        ) != null;
    }
}
