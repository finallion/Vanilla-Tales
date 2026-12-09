package com.lion.newtenants.tenant;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;

public final class Interior {
    private static final int MAX_RAY = 48;

    private Interior() {}

    public static boolean isInside(ServerWorld world, BlockBox bounds, BlockPos pos) {
        return isWalkable(world, pos) && isEnclosed(world, bounds, pos);
    }

    public static boolean isWalkable(ServerWorld world, BlockPos pos) {
        if (!isLoaded(world, pos) || !isPassable(world, pos) || !isPassable(world, pos.up())) {
            return false;
        }

        BlockPos below = pos.down();
        BlockState floor = world.getBlockState(below);
        return !floor.getCollisionShape(world, below).isEmpty() && !isNaturalTerrain(floor);
    }

    /// The diagonal rays find the open side of an outer corner between two wings.
    public static boolean isEnclosed(ServerWorld world, BlockBox bounds, BlockPos pos) {
        if (!TenantSpots.isRoofed(world, pos)) {
            return false;
        }

        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if ((dx != 0 || dz != 0) && !hitsWall(world, bounds, pos, dx, dz)) {
                    return false;
                }
            }
        }
        return true;
    }

    public static boolean isPassable(ServerWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return state.getCollisionShape(world, pos).isEmpty() && state.getFluidState().isEmpty();
    }

    public static boolean isNaturalTerrain(BlockState state) {
        return state.isIn(BlockTags.BASE_STONE_OVERWORLD) || state.isIn(BlockTags.DIRT) || state.isIn(BlockTags.SAND)
                || state.isOf(Blocks.GRAVEL);
    }

    public static boolean isLoaded(ServerWorld world, BlockPos pos) {
        return world.isChunkLoaded(ChunkPos.toLong(
                ChunkSectionPos.getSectionCoord(pos.getX()),
                ChunkSectionPos.getSectionCoord(pos.getZ())
        ));
    }

    public static boolean isLoaded(ServerWorld world, BlockBox box) {
        int maxX = ChunkSectionPos.getSectionCoord(box.getMaxX());
        int maxZ = ChunkSectionPos.getSectionCoord(box.getMaxZ());
        for (int x = ChunkSectionPos.getSectionCoord(box.getMinX()); x <= maxX; x++) {
            for (int z = ChunkSectionPos.getSectionCoord(box.getMinZ()); z <= maxZ; z++) {
                if (!world.isChunkLoaded(ChunkPos.toLong(x, z))) {
                    return false;
                }
            }
        }
        return true;
    }

    /// A ray that leaves the bounds before it meets a block runs into the open. An unloaded chunk counts as a wall.
    private static boolean hitsWall(ServerWorld world, BlockBox bounds, BlockPos pos, int dx, int dz) {
        BlockPos.Mutable cursor = pos.mutableCopy();
        for (int step = 0; step < MAX_RAY; step++) {
            cursor.move(dx, 0, dz);

            if (!isLoaded(world, cursor) || !world.getBlockState(cursor).getCollisionShape(world, cursor).isEmpty()) {
                return true;
            }

            if (!bounds.contains(cursor)) {
                return false;
            }
        }
        return true;
    }
}
