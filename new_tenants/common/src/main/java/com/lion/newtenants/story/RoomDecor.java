package com.lion.newtenants.story;

import com.lion.newtenants.site.BlockJournal;
import com.lion.newtenants.site.Site;
import com.lion.newtenants.site.SiteRecord;
import com.lion.newtenants.tenant.Doorways;
import com.lion.newtenants.tenant.Interior;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LanternBlock;
import net.minecraft.entity.decoration.painting.PaintingEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;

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
    static boolean carpet(Site site, SiteRecord record, BlockBox box, int radius, Block carpet) {
        ServerWorld world = site.world();

        if (!Interior.isLoaded(world, box.expand(1))) {
            return false;
        }

        LongSet beds = LongSets.EMPTY_SET;
        BlockPos center = box.getCenter();
        for (int y = box.getMinY() + 1; y <= box.getMaxY(); y++) {
            BlockPos middle = new BlockPos(center.getX(), y, center.getZ());
            for (int size = radius; size >= 1; size--) {
                List<BlockPos> cells = ring(middle, size);

                if (!cells.stream().allMatch(pos -> box.contains(pos) && Inhabited.isFreeSpot(site, beds, pos))) {
                    continue;
                }

                if (size == 1 && Inhabited.isFreeSpot(site, beds, middle)) {
                    cells.add(middle);
                }

                for (BlockPos pos : cells) {
                    record.changes.set(world, pos, carpet.getDefaultState());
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
                    cells.add(center.add(dx, 0, dz));
                }
            }
        }
        return cells;
    }

    static void placePots(Site site, SiteRecord record, BlockBox box, int count, Random random) {
        List<BlockPos> corners = new ArrayList<>();
        for (BlockPos pos : Inhabited.floorSpots(site, record, box)) {
            if (isCorner(site.world(), pos)) {
                corners.add(pos);
            }
        }
        List<BlockPos> order = Util.copyShuffled(corners.stream(), random);
        for (BlockPos corner : order.subList(0, Math.min(count, order.size()))) {
            placePot(site, record, corner, random);
        }
    }

    static void placePot(Site site, SiteRecord record, BlockPos pos, Random random) {
        ServerWorld world = site.world();

        if (Interior.isLoaded(world, pos) && world.getBlockState(pos).isAir()) {
            record.changes.set(world, pos, POTS.get(random.nextInt(POTS.size())).getDefaultState());
        }
    }

    static boolean lanternPost(Site site, SiteRecord record, BlockPos post, Block fence) {
        ServerWorld world = site.world();
        BlockPos lantern = post.up();

        if (!Interior.isLoaded(world, post) || !world.getBlockState(post).isAir()
                || !world.getBlockState(lantern).isAir()) {
            return false;
        }

        if (!Inhabited.setNearBeds(world, record, post, fence.getDefaultState())) {
            return false;
        }

        record.changes.set(world, post, Block.postProcessState(world.getBlockState(post), world, post));
        record.changes.set(world, lantern, Blocks.LANTERN.getDefaultState());
        record.lights.add(lantern);
        return true;
    }

    static boolean hangLantern(Site site, SiteRecord record, BlockPos pos) {
        ServerWorld world = site.world();
        BlockState lantern = Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING, true);

        if (!Interior.isLoaded(world, pos) || !world.getBlockState(pos).isAir() || !lantern.canPlaceAt(world, pos)) {
            return false;
        }

        record.changes.set(world, pos, lantern);
        record.lights.add(pos.toImmutable());
        return true;
    }

    static void hangPainting(Site site, BlockBox box, Random random) {
        ServerWorld world = site.world();
        List<BlockPos> floor = new ArrayList<>();
        for (BlockPos pos : Inhabited.cells(box)) {
            if (Inhabited.isFreeFloor(world, pos)) {
                floor.add(pos.toImmutable());
            }
        }
        for (BlockPos pos : Util.copyShuffled(floor.stream(), random)) {
            BlockPos spot = pos.up();
            Direction wall = Inhabited.wallSide(world, spot);

            if (wall == null || Inhabited.wallSide(world, pos) != wall) {
                continue;
            }

            PaintingEntity painting = PaintingEntity.placePainting(world, spot, wall.getOpposite()).orElse(null);

            if (painting != null && isAwayFromDoors(world, painting.getBoundingBox().contract(EDGE), wall, pos)) {
                BlockJournal.tagDecor(painting);
                world.spawnEntity(painting);
                return;
            }
        }
    }

    private static boolean isAwayFromDoors(ServerWorld world, Box area, Direction wall, BlockPos walkway) {
        Direction side = wall.rotateYClockwise();
        for (BlockPos cell : (Iterable<BlockPos>) BlockPos.stream(area)::iterator) {
            BlockPos floor = new BlockPos(cell.getX(), walkway.getY(), cell.getZ());

            if (!world.getBlockState(cell).isAir() || Doorways.isNearPassage(world, cell)
                    || Doorways.isNearPassage(world, floor)) {
                return false;
            }

            for (int step = -1; step <= 1; step++) {
                BlockPos behind = floor.offset(wall).offset(side, step);

                if (!isWall(world, behind, wall) || !isWall(world, behind.up(), wall)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean isWall(ServerWorld world, BlockPos pos, Direction wall) {
        return Interior.isLoaded(world, pos)
                && world.getBlockState(pos).isSideSolidFullSquare(world, pos, wall.getOpposite());
    }

    private static boolean isCorner(ServerWorld world, BlockPos pos) {
        Direction wall = Inhabited.wallSide(world, pos);

        if (wall == null) {
            return false;
        }

        for (Direction side : List.of(wall.rotateYClockwise(), wall.rotateYCounterclockwise())) {
            BlockPos other = pos.offset(side);

            if (world.getBlockState(other).isSideSolidFullSquare(world, other, side.getOpposite())) {
                return true;
            }
        }
        return false;
    }
}
