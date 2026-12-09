package com.lion.newtenants.story;

import com.lion.newtenants.NewTenants;
import com.lion.newtenants.site.BlockJournal;
import com.lion.newtenants.site.Site;
import com.lion.newtenants.site.SiteRecord;
import com.lion.newtenants.tenant.Doorways;
import com.lion.newtenants.tenant.Interior;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.block.BedBlock;
import net.minecraft.block.BellBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.DoorBlock;
import net.minecraft.inventory.LootableInventory;
import net.minecraft.block.enums.Attachment;
import net.minecraft.block.enums.BedPart;
import net.minecraft.loot.LootTable;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Property;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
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
    static final RegistryKey<LootTable> PANTRY =
            RegistryKey.of(RegistryKeys.LOOT_TABLE, Identifier.of(NewTenants.MOD_ID, "chests/inhabited_pantry"));

    private Inhabited() {}

    static void clearRemoved(Site site, SiteRecord record, BlockBox box) {
        replace(site, record, box, REMOVED, Blocks.AIR.getDefaultState());
    }

    static void replace(Site site, SiteRecord record, BlockBox box, TagKey<Block> tag, BlockState replacement) {
        ServerWorld world = site.world();
        for (BlockPos pos : positions(world, box, tag)) {
            record.changes.set(world, pos, replacement);
        }
    }

    static void replaceDoors(Site site, SiteRecord record, BlockBox box, Block door) {
        ServerWorld world = site.world();
        for (BlockPos pos : positions(world, box, IRON_DOORS)) {
            BlockState state = world.getBlockState(pos);

            if (state.contains(DoorBlock.HALF)) {
                record.changes.set(world, pos, copyProperties(state, door.getDefaultState()));
            }
        }
    }

    /// The journal sets blocks without shape updates, so the fences next to a new fence connect again here.
    static void replaceBars(Site site, SiteRecord record, BlockBox box, Block fence) {
        ServerWorld world = site.world();
        List<BlockPos> changed = positions(world, box, BARS);
        for (BlockPos pos : changed) {
            record.changes.set(world, pos, copyProperties(world.getBlockState(pos), fence.getDefaultState()));
        }

        LongSet done = new LongOpenHashSet();
        for (BlockPos pos : changed) {
            connect(world, record, pos, fence, done);
            for (Direction side : Direction.Type.HORIZONTAL) {
                BlockPos next = pos.offset(side);

                if (record.changes.contains(next)) {
                    connect(world, record, next, fence, done);
                }
            }
        }
    }

    private static void connect(ServerWorld world, SiteRecord record, BlockPos pos, Block fence, LongSet done) {
        BlockState state = world.getBlockState(pos);

        if (state.isOf(fence) && done.add(pos.asLong())) {
            record.changes.set(world, pos, Block.postProcessState(state, world, pos));
        }
    }

    static boolean placeContainer(
            Site site,
            SiteRecord record,
            BlockPos pos,
            BlockState container,
            RegistryKey<LootTable> loot
    ) {
        ServerWorld world = site.world();

        if (!Interior.isLoaded(world, pos) || !world.getBlockState(pos).isAir()) {
            return false;
        }

        if (!setNearBeds(world, record, pos, container)) {
            return false;
        }

        LootableInventory.setLootTable(world, world.getRandom(), pos, loot);
        return true;
    }

    /// Takes the block back when it narrows the way to a bed.
    static boolean setNearBeds(ServerWorld world, SiteRecord record, BlockPos pos, BlockState state) {
        BlockState before = world.getBlockState(pos);
        record.changes.set(world, pos, state);

        if (!Doorways.isBedNearPassage(world, record.beds, pos)) {
            return true;
        }

        world.setBlockState(pos, before, BlockJournal.SILENT);
        return false;
    }

    static BlockState chestAgainstWall(ServerWorld world, BlockPos pos) {
        Direction wall = wallSide(world, pos);
        return wall == null ? Blocks.CHEST.getDefaultState()
                : Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, wall.getOpposite());
    }

    static boolean placeBell(Site site, SiteRecord record, BlockBox box) {
        BlockPos center = box.getCenter();
        BlockPos spot = floorSpots(site, record, box)
                .stream()
                .min(Comparator.comparingDouble(pos -> pos.getSquaredDistance(center)))
                .orElse(null);

        if (spot == null) {
            return false;
        }

        BlockState bell = Blocks.BELL.getDefaultState()
                .with(BellBlock.ATTACHMENT, Attachment.FLOOR)
                .with(BellBlock.FACING, Direction.NORTH);
        return setNearBeds(site.world(), record, spot, bell);
    }

    static List<WallSpot> wallSpots(Site site, SiteRecord record, BlockBox box) {
        List<WallSpot> spots = new ArrayList<>();
        for (BlockPos pos : floorSpots(site, record, box)) {
            Direction wall = wallSide(site.world(), pos);

            if (wall != null) {
                spots.add(new WallSpot(pos, wall));
            }
        }
        return spots;
    }

    static List<BlockPos> floorSpots(Site site, SiteRecord record, BlockBox box) {
        ServerWorld world = site.world();
        LongSet beds = bedCells(world, record);
        List<BlockPos> spots = new ArrayList<>();

        if (!Interior.isLoaded(world, box.expand(1))) {
            return spots;
        }

        for (BlockPos pos : cells(box)) {
            if (isFreeSpot(site, beds, pos)) {
                spots.add(pos.toImmutable());
            }
        }
        return spots;
    }

    static boolean isFreeSpot(Site site, LongSet beds, BlockPos pos) {
        ServerWorld world = site.world();
        return Interior.isLoaded(world, pos) && !beds.contains(pos.asLong()) && isFreeFloor(world, pos)
                && !Doorways.isNearPassage(world, pos) && Interior.isEnclosed(world, site.bounds(), pos);
    }

    static boolean isFreeFloor(ServerWorld world, BlockPos pos) {
        BlockPos below = pos.down();
        BlockState floor = world.getBlockState(below);
        return world.getBlockState(pos).isAir() && world.getBlockState(pos.up()).isAir()
                && floor.isSideSolidFullSquare(world, below, Direction.UP) && !Interior.isNaturalTerrain(floor);
    }

    /// A villager steps into a bed from the cell beyond the foot, so that cell stays free too.
    static LongSet bedCells(ServerWorld world, SiteRecord record) {
        LongSet cells = new LongOpenHashSet();
        for (BlockPos head : record.beds) {
            BlockState bed = Interior.isLoaded(world, head) ? world.getBlockState(head) : Blocks.AIR.getDefaultState();

            if (bed.getBlock() instanceof BedBlock && bed.get(BedBlock.PART) == BedPart.HEAD) {
                Direction back = bed.get(BedBlock.FACING).getOpposite();
                cells.add(head.asLong());
                cells.add(head.offset(back).asLong());
                cells.add(head.offset(back, 2).asLong());
            }
        }
        return cells;
    }

    static boolean hasBed(SiteRecord record, BlockBox box) {
        return record.beds.stream().anyMatch(box::contains);
    }

    @Nullable
    static Direction wallSide(ServerWorld world, BlockPos pos) {
        for (Direction side : Direction.Type.HORIZONTAL) {
            BlockPos wall = pos.offset(side);

            if (Interior.isLoaded(world, wall)
                    && world.getBlockState(wall).isSideSolidFullSquare(world, wall, side.getOpposite())) {
                return side;
            }
        }
        return null;
    }

    static BlockState copyProperties(BlockState from, BlockState to) {
        BlockState result = to;
        for (Property<?> property : from.getProperties()) {
            if (result.contains(property)) {
                result = copy(from, result, property);
            }
        }
        return result;
    }

    private static <T extends Comparable<T>> BlockState copy(BlockState from, BlockState to, Property<T> property) {
        return to.with(property, from.get(property));
    }

    private static List<BlockPos> positions(ServerWorld world, BlockBox box, TagKey<Block> tag) {
        List<BlockPos> found = new ArrayList<>();

        if (!Interior.isLoaded(world, box)) {
            return found;
        }

        for (BlockPos pos : cells(box)) {
            if (world.getBlockState(pos).isIn(tag)) {
                found.add(pos.toImmutable());
            }
        }
        return found;
    }

    /// The positions are mutable. Copy one before it is kept.
    static Iterable<BlockPos> cells(BlockBox box) {
        return BlockPos.stream(box)::iterator;
    }

    private static TagKey<Block> tag(String path) {
        return TagKey.of(RegistryKeys.BLOCK, Identifier.of(NewTenants.MOD_ID, path));
    }

    record WallSpot(BlockPos pos, Direction wall) {}
}
