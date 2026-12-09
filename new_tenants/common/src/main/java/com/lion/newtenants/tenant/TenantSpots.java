package com.lion.newtenants.tenant;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

public final class TenantSpots {
    private static final int NEAR_RADIUS = 3;
    private static final int SPREAD_SPACING = 4;
    private static final int SPREAD_ROUNDS = 2;

    private TenantSpots() {}

    public static List<BlockPos> corners(ServerLevel world, BoundingBox box) {
        List<BlockPos> corners = new ArrayList<>();
        for (BlockPos pos : (Iterable<BlockPos>) BlockPos.betweenClosedStream(box)::iterator) {
            if (!Interior.isLoaded(world, pos) || !world.getBlockState(pos).isAir()
                    || !isRoofed(world, pos)) {
                continue;
            }

            BlockPos below = pos.below();

            if (!world.getBlockState(below).isFaceSturdy(world, below, Direction.UP)) {
                continue;
            }

            boolean north = isWall(world, pos, Direction.NORTH);
            boolean south = isWall(world, pos, Direction.SOUTH);
            boolean east = isWall(world, pos, Direction.EAST);
            boolean west = isWall(world, pos, Direction.WEST);

            if ((north || south) && (east || west)) {
                corners.add(pos.immutable());
            }
        }
        return corners;
    }

    private static boolean isWall(ServerLevel world, BlockPos pos, Direction side) {
        BlockPos wall = pos.relative(side);
        return Interior.isLoaded(world, wall)
                && world.getBlockState(wall).isFaceSturdy(world, wall, side.getOpposite());
    }

    @Nullable
    public static BlockPos inside(ServerLevel world, BoundingBox box, int tries, Predicate<BlockPos> accepts) {
        RandomSource random = world.getRandom();
        for (int i = 0; i < tries; i++) {
            BlockPos pos = new BlockPos(
                    random.nextIntBetweenInclusive(box.minX(), box.maxX()),
                    random.nextIntBetweenInclusive(box.minY(), box.maxY()),
                    random.nextIntBetweenInclusive(box.minZ(), box.maxZ())
            );

            if (isSpot(world, pos) && accepts.test(pos)) {
                return pos;
            }
        }
        return null;
    }

    /// Takes one spot per piece in random piece order. A second round starts when the pieces run out.
    public static List<BlockPos> spread(
            ServerLevel world,
            List<BoundingBox> pieces,
            int count,
            int tries,
            Predicate<BlockPos> accepts
    ) {
        List<BoundingBox> order = Util.toShuffledList(pieces.stream(), world.getRandom());

        List<BlockPos> spots = new ArrayList<>();
        Predicate<BlockPos> apart = pos -> spots.stream()
                .noneMatch(spot -> spot.closerThan(pos, SPREAD_SPACING));
        for (int round = 0; round < SPREAD_ROUNDS && spots.size() < count; round++) {
            for (BoundingBox piece : order) {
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

    public static boolean isRoofed(ServerLevel world, BlockPos pos) {
        return Interior.isLoaded(world, pos)
                && world.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) > pos.getY() + 1;
    }

    @Nullable
    public static BlockPos onTop(ServerLevel world, BoundingBox box, int tries) {
        RandomSource random = world.getRandom();
        for (int i = 0; i < tries; i++) {
            BlockPos column = new BlockPos(
                    random.nextIntBetweenInclusive(box.minX(), box.maxX()),
                    0,
                    random.nextIntBetweenInclusive(box.minZ(), box.maxZ())
            );

            if (!Interior.isLoaded(world, column)) {
                continue;
            }

            BlockPos top = world.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);

            if (top.getY() >= box.minY() && isSpot(world, top)) {
                return top;
            }
        }
        return null;
    }

    @Nullable
    public static BlockPos near(ServerLevel world, BlockPos center, int tries, Predicate<BlockPos> accepts) {
        return nearest(world, center, tries, pos -> isSpot(world, pos) && accepts.test(pos));
    }

    @Nullable
    private static BlockPos nearest(ServerLevel world, BlockPos center, int tries, Predicate<BlockPos> valid) {
        RandomSource random = world.getRandom();
        for (int i = 0; i < tries; i++) {
            BlockPos pos = center.offset(
                    random.nextIntBetweenInclusive(-NEAR_RADIUS, NEAR_RADIUS),
                    random.nextIntBetweenInclusive(-1, 1),
                    random.nextIntBetweenInclusive(-NEAR_RADIUS, NEAR_RADIUS)
            );

            if (valid.test(pos)) {
                return pos;
            }
        }
        return valid.test(center) ? center : null;
    }

    private static boolean isSpot(ServerLevel world, BlockPos pos) {
        if (!Interior.isLoaded(world, pos)) {
            return false;
        }

        BlockPos below = pos.below();
        return !world.getBlockState(below).getCollisionShape(world, below).isEmpty()
                && isFree(world, pos)
                && isFree(world, pos.above());
    }

    private static boolean isFree(ServerLevel world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return state.getCollisionShape(world, pos).isEmpty() && state.getFluidState().isEmpty();
    }
}
