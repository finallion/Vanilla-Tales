package com.lion.newtenants.story;

import com.lion.newtenants.NewTenants;
import com.lion.newtenants.site.BlockJournal;
import com.lion.newtenants.site.Site;
import com.lion.newtenants.site.SiteRecord;
import com.lion.newtenants.tenant.Doorways;
import com.lion.newtenants.tenant.Interior;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/// Every block change goes through the site journal, so a reset puts the original blocks back.
final class Inhabited {
    static final TagKey<Block> REMOVED = tag("inhabited_removed");
    static final TagKey<Block> IRON_DOORS = tag("inhabited_iron_doors");
    static final TagKey<Block> BARS = tag("inhabited_bars");
    static final TagKey<Block> SPAWNERS = tag("inhabited_spawners");
    static final TagKey<Block> LAVA = tag("inhabited_lava");
    static final TagKey<Block> SOIL_FLOOR = tag("inhabited_soil_floor");
    static final TagKey<Block> GARRISON_FLOOR = tag("garrison_floor");
    static final ResourceKey<LootTable> PANTRY =
            ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(NewTenants.MOD_ID, "chests/inhabited_pantry"));

    private Inhabited() {}

    static void clearRemoved(Site site, SiteRecord record, BoundingBox box) {
        replace(site, record, box, REMOVED, Blocks.AIR.defaultBlockState());
    }

    static void replace(Site site, SiteRecord record, BoundingBox box, TagKey<Block> tag, BlockState replacement) {
        ServerLevel world = site.world();
        for (BlockPos pos : positions(world, box, tag)) {
            record.changes.set(world, pos, replacement);
        }
    }

    static void replaceDoors(Site site, SiteRecord record, BoundingBox box, Block door) {
        ServerLevel world = site.world();
        for (BlockPos pos : positions(world, box, IRON_DOORS)) {
            BlockState state = world.getBlockState(pos);

            if (state.hasProperty(DoorBlock.HALF)) {
                record.changes.set(world, pos, copyProperties(state, door.defaultBlockState()));
            }
        }
    }

    /// The journal sets blocks without shape updates, so the fences next to a new fence connect again here.
    static void replaceBars(Site site, SiteRecord record, BoundingBox box, Block fence) {
        ServerLevel world = site.world();
        List<BlockPos> changed = positions(world, box, BARS);
        for (BlockPos pos : changed) {
            record.changes.set(world, pos, copyProperties(world.getBlockState(pos), fence.defaultBlockState()));
        }

        LongSet done = new LongOpenHashSet();
        for (BlockPos pos : changed) {
            connect(world, record, pos, fence, done);
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos next = pos.relative(side);

                if (record.changes.contains(next)) {
                    connect(world, record, next, fence, done);
                }
            }
        }
    }

    private static void connect(ServerLevel world, SiteRecord record, BlockPos pos, Block fence, LongSet done) {
        BlockState state = world.getBlockState(pos);

        if (state.is(fence) && done.add(pos.asLong())) {
            record.changes.set(world, pos, Block.updateFromNeighbourShapes(state, world, pos));
        }
    }

    static boolean placeContainer(
            Site site,
            SiteRecord record,
            BlockPos pos,
            BlockState container,
            ResourceKey<LootTable> loot
    ) {
        ServerLevel world = site.world();

        if (!Interior.isLoaded(world, pos) || !world.getBlockState(pos).isAir()) {
            return false;
        }

        if (!setNearBeds(world, record, pos, container)) {
            return false;
        }

        RandomizableContainer.setBlockEntityLootTable(world, world.getRandom(), pos, loot);
        return true;
    }

    /// Takes the block back when it narrows the way to a bed.
    static boolean setNearBeds(ServerLevel world, SiteRecord record, BlockPos pos, BlockState state) {
        BlockState before = world.getBlockState(pos);
        record.changes.set(world, pos, state);

        if (!Doorways.isBedNearPassage(world, record.beds, pos)) {
            return true;
        }

        world.setBlock(pos, before, BlockJournal.SILENT);
        return false;
    }

    static BlockState chestAgainstWall(ServerLevel world, BlockPos pos) {
        Direction wall = wallSide(world, pos);
        return wall == null ? Blocks.CHEST.defaultBlockState()
                : Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, wall.getOpposite());
    }

    static boolean placeBell(Site site, SiteRecord record, BoundingBox box) {
        BlockPos center = box.getCenter();
        BlockPos spot = floorSpots(site, record, box)
                .stream()
                .min(Comparator.comparingDouble(pos -> pos.distSqr(center)))
                .orElse(null);

        if (spot == null) {
            return false;
        }

        BlockState bell = Blocks.BELL.defaultBlockState()
                .setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR)
                .setValue(BellBlock.FACING, Direction.NORTH);
        return setNearBeds(site.world(), record, spot, bell);
    }

    static List<WallSpot> wallSpots(Site site, SiteRecord record, BoundingBox box) {
        List<WallSpot> spots = new ArrayList<>();
        for (BlockPos pos : floorSpots(site, record, box)) {
            Direction wall = wallSide(site.world(), pos);

            if (wall != null) {
                spots.add(new WallSpot(pos, wall));
            }
        }
        return spots;
    }

    static List<BlockPos> floorSpots(Site site, SiteRecord record, BoundingBox box) {
        ServerLevel world = site.world();
        LongSet beds = bedCells(world, record);
        List<BlockPos> spots = new ArrayList<>();

        if (!Interior.isLoaded(world, box.inflatedBy(1))) {
            return spots;
        }

        for (BlockPos pos : cells(box)) {
            if (isFreeSpot(site, beds, pos)) {
                spots.add(pos.immutable());
            }
        }
        return spots;
    }

    static boolean isFreeSpot(Site site, LongSet beds, BlockPos pos) {
        ServerLevel world = site.world();
        return Interior.isLoaded(world, pos) && !beds.contains(pos.asLong()) && isFreeFloor(world, pos)
                && !Doorways.isNearPassage(world, pos) && Interior.isEnclosed(world, site.bounds(), pos);
    }

    static boolean isFreeFloor(ServerLevel world, BlockPos pos) {
        BlockPos below = pos.below();
        BlockState floor = world.getBlockState(below);
        return world.getBlockState(pos).isAir() && world.getBlockState(pos.above()).isAir()
                && floor.isFaceSturdy(world, below, Direction.UP) && !Interior.isNaturalTerrain(floor);
    }

    /// A villager steps into a bed from the cell beyond the foot, so that cell stays free too.
    static LongSet bedCells(ServerLevel world, SiteRecord record) {
        LongSet cells = new LongOpenHashSet();
        for (BlockPos head : record.beds) {
            BlockState bed = Interior.isLoaded(world, head) ? world.getBlockState(head) : Blocks.AIR.defaultBlockState();

            if (bed.getBlock() instanceof BedBlock && bed.getValue(BedBlock.PART) == BedPart.HEAD) {
                Direction back = bed.getValue(BedBlock.FACING).getOpposite();
                cells.add(head.asLong());
                cells.add(head.relative(back).asLong());
                cells.add(head.relative(back, 2).asLong());
            }
        }
        return cells;
    }

    static boolean hasBed(SiteRecord record, BoundingBox box) {
        return record.beds.stream().anyMatch(box::isInside);
    }

    @Nullable
    static Direction wallSide(ServerLevel world, BlockPos pos) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos wall = pos.relative(side);

            if (Interior.isLoaded(world, wall)
                    && world.getBlockState(wall).isFaceSturdy(world, wall, side.getOpposite())) {
                return side;
            }
        }
        return null;
    }

    static BlockState copyProperties(BlockState from, BlockState to) {
        BlockState result = to;
        for (Property<?> property : from.getProperties()) {
            if (result.hasProperty(property)) {
                result = copy(from, result, property);
            }
        }
        return result;
    }

    private static <T extends Comparable<T>> BlockState copy(BlockState from, BlockState to, Property<T> property) {
        return to.setValue(property, from.getValue(property));
    }

    private static List<BlockPos> positions(ServerLevel world, BoundingBox box, TagKey<Block> tag) {
        List<BlockPos> found = new ArrayList<>();

        if (!Interior.isLoaded(world, box)) {
            return found;
        }

        for (BlockPos pos : cells(box)) {
            if (world.getBlockState(pos).is(tag)) {
                found.add(pos.immutable());
            }
        }
        return found;
    }

    /// The positions are mutable. Copy one before it is kept.
    static Iterable<BlockPos> cells(BoundingBox box) {
        return BlockPos.betweenClosedStream(box)::iterator;
    }

    private static TagKey<Block> tag(String path) {
        return TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(NewTenants.MOD_ID, path));
    }

    record WallSpot(BlockPos pos, Direction wall) {}
}
