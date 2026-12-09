package com.lion.newtenants.story;

import com.lion.newtenants.site.BlockJournal;
import com.lion.newtenants.site.Site;
import com.lion.newtenants.site.SiteRecord;
import com.lion.newtenants.tenant.Doorways;
import com.lion.newtenants.tenant.Interior;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

final class RoomDecor {
    private static final double EDGE = 1.0E-3;
    private static final List<Block> POTS = List.of(
            Blocks.POTTED_OXEYE_DAISY,
            Blocks.POTTED_ALLIUM,
            Blocks.POTTED_AZURE_BLUET,
            Blocks.POTTED_RED_TULIP,
            Blocks.POTTED_BLUE_ORCHID,
            Blocks.POTTED_WHITE_TULIP,
            Blocks.POTTED_POPPY,
            Blocks.POTTED_DANDELION
    );

    private RoomDecor() {}

    /// Lays one closed ring around the box center on the lowest floor where every cell of it is free.
    static boolean carpet(Site site, SiteRecord record, BoundingBox box, int radius, Block carpet) {
        ServerLevel world = site.world();

        if (!Interior.isLoaded(world, box.inflatedBy(1))) {
            return false;
        }

        LongSet beds = LongSets.EMPTY_SET;
        BlockPos center = box.getCenter();
        for (int y = box.minY() + 1; y <= box.maxY(); y++) {
            BlockPos middle = new BlockPos(center.getX(), y, center.getZ());
            for (int size = radius; size >= 1; size--) {
                List<BlockPos> cells = ring(middle, size);

                if (!cells.stream().allMatch(pos -> box.isInside(pos) && Inhabited.isFreeSpot(site, beds, pos))) {
                    continue;
                }

                if (size == 1 && Inhabited.isFreeSpot(site, beds, middle)) {
                    cells.add(middle);
                }

                for (BlockPos pos : cells) {
                    record.changes.set(world, pos, carpet.defaultBlockState());
                }
                return true;
            }
        }
        return false;
    }

    private static List<BlockPos> ring(BlockPos center, int radius) {
        List<BlockPos> cells = new ArrayList<>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) == radius) {
                    cells.add(center.offset(dx, 0, dz));
                }
            }
        }
        return cells;
    }

    static void placePots(Site site, SiteRecord record, BoundingBox box, int count, RandomSource random) {
        List<BlockPos> corners = new ArrayList<>();
        for (BlockPos pos : Inhabited.floorSpots(site, record, box)) {
            if (isCorner(site.world(), pos)) {
                corners.add(pos);
            }
        }
        List<BlockPos> order = Util.toShuffledList(corners.stream(), random);
        for (BlockPos corner : order.subList(0, Math.min(count, order.size()))) {
            placePot(site, record, corner, random);
        }
    }

    static void placePot(Site site, SiteRecord record, BlockPos pos, RandomSource random) {
        ServerLevel world = site.world();

        if (Interior.isLoaded(world, pos) && world.getBlockState(pos).isAir()) {
            record.changes.set(world, pos, POTS.get(random.nextInt(POTS.size())).defaultBlockState());
        }
    }

    static boolean lanternPost(Site site, SiteRecord record, BlockPos post, Block fence) {
        ServerLevel world = site.world();
        BlockPos lantern = post.above();

        if (!Interior.isLoaded(world, post) || !world.getBlockState(post).isAir()
                || !world.getBlockState(lantern).isAir()) {
            return false;
        }

        if (!Inhabited.setNearBeds(world, record, post, fence.defaultBlockState())) {
            return false;
        }

        record.changes.set(world, post, Block.updateFromNeighbourShapes(world.getBlockState(post), world, post));
        record.changes.set(world, lantern, Blocks.LANTERN.defaultBlockState());
        record.lights.add(lantern);
        return true;
    }

    static boolean hangLantern(Site site, SiteRecord record, BlockPos pos) {
        ServerLevel world = site.world();
        BlockState lantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);

        if (!Interior.isLoaded(world, pos) || !world.getBlockState(pos).isAir() || !lantern.canSurvive(world, pos)) {
            return false;
        }

        record.changes.set(world, pos, lantern);
        record.lights.add(pos.immutable());
        return true;
    }

    static void hangPainting(Site site, BoundingBox box, RandomSource random) {
        ServerLevel world = site.world();
        List<BlockPos> floor = new ArrayList<>();
        for (BlockPos pos : Inhabited.cells(box)) {
            if (Inhabited.isFreeFloor(world, pos)) {
                floor.add(pos.immutable());
            }
        }
        for (BlockPos pos : Util.toShuffledList(floor.stream(), random)) {
            BlockPos spot = pos.above();
            Direction wall = Inhabited.wallSide(world, spot);

            if (wall == null || Inhabited.wallSide(world, pos) != wall) {
                continue;
            }

            Painting painting = Painting.create(world, spot, wall.getOpposite()).orElse(null);

            if (painting != null && isAwayFromDoors(world, painting.getBoundingBox().deflate(EDGE), wall, pos)) {
                BlockJournal.tagDecor(painting);
                world.addFreshEntity(painting);
                return;
            }
        }
    }

    private static boolean isAwayFromDoors(ServerLevel world, AABB area, Direction wall, BlockPos walkway) {
        Direction side = wall.getClockWise();
        for (BlockPos cell : (Iterable<BlockPos>) BlockPos.betweenClosedStream(area)::iterator) {
            BlockPos floor = new BlockPos(cell.getX(), walkway.getY(), cell.getZ());

            if (!world.getBlockState(cell).isAir() || Doorways.isNearPassage(world, cell)
                    || Doorways.isNearPassage(world, floor)) {
                return false;
            }

            for (int step = -1; step <= 1; step++) {
                BlockPos behind = floor.relative(wall).relative(side, step);

                if (!isWall(world, behind, wall) || !isWall(world, behind.above(), wall)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean isWall(ServerLevel world, BlockPos pos, Direction wall) {
        return Interior.isLoaded(world, pos)
                && world.getBlockState(pos).isFaceSturdy(world, pos, wall.getOpposite());
    }

    private static boolean isCorner(ServerLevel world, BlockPos pos) {
        Direction wall = Inhabited.wallSide(world, pos);

        if (wall == null) {
            return false;
        }

        for (Direction side : List.of(wall.getClockWise(), wall.getCounterClockWise())) {
            BlockPos other = pos.relative(side);

            if (world.getBlockState(other).isFaceSturdy(world, other, side.getOpposite())) {
                return true;
            }
        }
        return false;
    }
}
