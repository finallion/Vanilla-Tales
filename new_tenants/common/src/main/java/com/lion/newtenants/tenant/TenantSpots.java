package com.lion.newtenants.tenant;

import net.minecraft.block.BlockState;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

public final class TenantSpots {
    private static final int NEAR_RADIUS = 3;
    private static final int SPREAD_SPACING = 4;
    private static final int SPREAD_ROUNDS = 2;

    private TenantSpots() {}

    public static List<BlockPos> corners(ServerWorld world, BlockBox box) {
        List<BlockPos> corners = new ArrayList<>();
        for (BlockPos pos : (Iterable<BlockPos>) BlockPos.stream(box)::iterator) {
            if (!Interior.isLoaded(world, pos) || !world.getBlockState(pos).isAir()
                    || !isRoofed(world, pos)) {
                continue;
            }

            BlockPos below = pos.down();

            if (!world.getBlockState(below).isSideSolidFullSquare(world, below, Direction.UP)) {
                continue;
            }

            boolean north = isWall(world, pos, Direction.NORTH);
            boolean south = isWall(world, pos, Direction.SOUTH);
            boolean east = isWall(world, pos, Direction.EAST);
            boolean west = isWall(world, pos, Direction.WEST);

            if ((north || south) && (east || west)) {
                corners.add(pos.toImmutable());
            }
        }
        return corners;
    }

    private static boolean isWall(ServerWorld world, BlockPos pos, Direction side) {
        BlockPos wall = pos.offset(side);
        return Interior.isLoaded(world, wall)
                && world.getBlockState(wall).isSideSolidFullSquare(world, wall, side.getOpposite());
    }

    @Nullable
    public static BlockPos inside(ServerWorld world, BlockBox box, int tries, Predicate<BlockPos> accepts) {
        Random random = world.getRandom();
        for (int i = 0; i < tries; i++) {
            BlockPos pos = new BlockPos(
                    random.nextBetween(box.getMinX(), box.getMaxX()),
                    random.nextBetween(box.getMinY(), box.getMaxY()),
                    random.nextBetween(box.getMinZ(), box.getMaxZ())
            );

            if (isSpot(world, pos) && accepts.test(pos)) {
                return pos;
            }
        }
        return null;
    }

    /// Takes one spot per piece in random piece order. A second round starts when the pieces run out.
    public static List<BlockPos> spread(
            ServerWorld world,
            List<BlockBox> pieces,
            int count,
            int tries,
            Predicate<BlockPos> accepts
    ) {
        List<BlockBox> order = Util.copyShuffled(pieces.stream(), world.getRandom());

        List<BlockPos> spots = new ArrayList<>();
        Predicate<BlockPos> apart = pos -> spots.stream()
                .noneMatch(spot -> spot.isWithinDistance(pos, SPREAD_SPACING));
        for (int round = 0; round < SPREAD_ROUNDS && spots.size() < count; round++) {
            for (BlockBox piece : order) {
                if (spots.size() >= count) {
                    break;
                }

                BlockPos spot = inside(world, piece, tries, accepts.and(apart));

                if (spot != null) {
                    spots.add(spot);
                }
            }
        }
        return spots;
    }

    public static boolean isRoofed(ServerWorld world, BlockPos pos) {
        return Interior.isLoaded(world, pos)
                && world.getTopY(Heightmap.Type.MOTION_BLOCKING, pos.getX(), pos.getZ()) > pos.getY() + 1;
    }

    @Nullable
    public static BlockPos onTop(ServerWorld world, BlockBox box, int tries) {
        Random random = world.getRandom();
        for (int i = 0; i < tries; i++) {
            BlockPos column = new BlockPos(
                    random.nextBetween(box.getMinX(), box.getMaxX()),
                    0,
                    random.nextBetween(box.getMinZ(), box.getMaxZ())
            );

            if (!Interior.isLoaded(world, column)) {
                continue;
            }

            BlockPos top = world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, column);

            if (top.getY() >= box.getMinY() && isSpot(world, top)) {
                return top;
            }
        }
        return null;
    }

    @Nullable
    public static BlockPos near(ServerWorld world, BlockPos center, int tries, Predicate<BlockPos> accepts) {
        return nearest(world, center, tries, pos -> isSpot(world, pos) && accepts.test(pos));
    }

    @Nullable
    private static BlockPos nearest(ServerWorld world, BlockPos center, int tries, Predicate<BlockPos> valid) {
        Random random = world.getRandom();
        for (int i = 0; i < tries; i++) {
            BlockPos pos = center.add(
                    random.nextBetween(-NEAR_RADIUS, NEAR_RADIUS),
                    random.nextBetween(-1, 1),
                    random.nextBetween(-NEAR_RADIUS, NEAR_RADIUS)
            );

            if (valid.test(pos)) {
                return pos;
            }
        }
        return valid.test(center) ? center : null;
    }

    private static boolean isSpot(ServerWorld world, BlockPos pos) {
        if (!Interior.isLoaded(world, pos)) {
            return false;
        }

        BlockPos below = pos.down();
        return !world.getBlockState(below).getCollisionShape(world, below).isEmpty()
                && isFree(world, pos)
                && isFree(world, pos.up());
    }

    private static boolean isFree(ServerWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return state.getCollisionShape(world, pos).isEmpty() && state.getFluidState().isEmpty();
    }
}
