package com.lion.newtenants.tenant;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

public final class Interior {
    private static final int MAX_RAY = 48;

    private Interior() {}

    public static boolean isInside(ServerLevel world, BoundingBox bounds, BlockPos pos) {
        return isWalkable(world, pos) && isEnclosed(world, bounds, pos);
    }

    public static boolean isWalkable(ServerLevel world, BlockPos pos) {
        if (!isLoaded(world, pos) || !isPassable(world, pos) || !isPassable(world, pos.above())) {
            return false;
        }

        BlockPos below = pos.below();
        BlockState floor = world.getBlockState(below);
        return !floor.getCollisionShape(world, below).isEmpty() && !isNaturalTerrain(floor);
    }

    /// The diagonal rays find the open side of an outer corner between two wings.
    public static boolean isEnclosed(ServerLevel world, BoundingBox bounds, BlockPos pos) {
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

    public static boolean isPassable(ServerLevel world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return state.getCollisionShape(world, pos).isEmpty() && state.getFluidState().isEmpty();
    }

    public static boolean isNaturalTerrain(BlockState state) {
        return state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.SUBSTRATE_OVERWORLD) || state.is(BlockTags.SAND)
                || state.is(Blocks.GRAVEL);
    }

    public static boolean isLoaded(ServerLevel world, BlockPos pos) {
        return world.areEntitiesLoaded(ChunkPos.pack(
                SectionPos.blockToSectionCoord(pos.getX()),
                SectionPos.blockToSectionCoord(pos.getZ())
        ));
    }

    public static boolean isLoaded(ServerLevel world, BoundingBox box) {
        int maxX = SectionPos.blockToSectionCoord(box.maxX());
        int maxZ = SectionPos.blockToSectionCoord(box.maxZ());
        for (int x = SectionPos.blockToSectionCoord(box.minX()); x <= maxX; x++) {
            for (int z = SectionPos.blockToSectionCoord(box.minZ()); z <= maxZ; z++) {
                if (!world.areEntitiesLoaded(ChunkPos.pack(x, z))) {
                    return false;
                }
            }
        }
        return true;
    }

    /// A ray that leaves the bounds before it meets a block runs into the open. An unloaded chunk counts as a wall.
    private static boolean hitsWall(ServerLevel world, BoundingBox bounds, BlockPos pos, int dx, int dz) {
        BlockPos.MutableBlockPos cursor = pos.mutable();
        for (int step = 0; step < MAX_RAY; step++) {
            cursor.move(dx, 0, dz);

            if (!isLoaded(world, cursor) || !world.getBlockState(cursor).getCollisionShape(world, cursor).isEmpty()) {
                return true;
            }

            if (!bounds.isInside(cursor)) {
                return false;
            }
        }
        return true;
    }
}
