package com.lion.golempatrol.village;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/// A natural village with a bell: its houses, the patrol route past their doors, and the night post of each golem.
public final class Village {
    public enum Phase { DAY, DUSK, NIGHT }

    public record House(BlockPos door, BlockPos guardSpot) {}

    private static final int HOUSE_INTERVAL = 1200;
    private static final int POST_INTERVAL = 100;
    private static final int[] GUARD_STEPS = {2, 3, 1};
    private static final long NEVER = Long.MIN_VALUE / 2;

    private static final int BELL_INTERVAL = 100;
    private static final int PRUNE_THRESHOLD = 32;
    private static final long IDLE_TICKS = 12000L;

    private record BellLookup(@Nullable BlockPos bell, long tick) {}

    private static final Map<ServerLevel, Map<BlockPos, Village>> CACHE = new WeakHashMap<>();
    private static final Map<IronGolem, BellLookup> BELL_BY_GOLEM = new WeakHashMap<>();

    private final BlockPos bell;
    private List<House> houses = List.of();
    private List<BlockPos> route = List.of();
    private Map<UUID, BlockPos> posts = Map.of();
    private final Map<UUID, Long> unreachableUntil = new HashMap<>();
    private long housesBuiltAt = NEVER;
    private long postsBuiltAt = NEVER;

    private Village(BlockPos bell) {
        this.bell = bell;
    }

    public BlockPos bell() {
        return this.bell;
    }

    public List<BlockPos> route() {
        return this.route;
    }

    @Nullable
    public BlockPos postOf(IronGolem golem) {
        return this.posts.get(golem.getUUID());
    }

    /// The post goes to another golem at once. This golem gets no post until the time has passed.
    public void giveUpPost(IronGolem golem, long until) {
        this.unreachableUntil.put(golem.getUUID(), until);
        this.postsBuiltAt = NEVER;
    }

    @Nullable
    public static Phase phase(Level world) {
        if (world.dimensionType().hasFixedTime()) {
            return null;
        }

        long time = world.getDefaultClockTime() % 24000L;

        if (time >= 12000L && time < 13000L) {
            return Phase.DUSK;
        }

        if (time >= 13000L && time < 23000L) {
            return Phase.NIGHT;
        }

        return Phase.DAY;
    }

    /// Null outside a natural village or when the village has no bell.
    @Nullable
    public static Village of(ServerLevel world, IronGolem golem) {
        BlockPos bell = bellOf(world, golem);

        if (bell == null) {
            return null;
        }

        Map<BlockPos, Village> villages = CACHE.computeIfAbsent(world, w -> new HashMap<>());

        if (villages.size() > PRUNE_THRESHOLD) {
            villages.values().removeIf(cached -> cached.isIdle(world.getGameTime()));
        }

        Village village = villages.computeIfAbsent(bell, Village::new);
        village.refresh(world);
        return village;
    }

    @Nullable
    private static BlockPos bellOf(ServerLevel world, IronGolem golem) {
        long time = world.getGameTime();
        BellLookup lookup = BELL_BY_GOLEM.get(golem);

        if (lookup == null || time - lookup.tick() >= BELL_INTERVAL || time < lookup.tick()) {
            lookup = new BellLookup(findBell(world, golem.blockPosition()), time);
            BELL_BY_GOLEM.put(golem, lookup);
        }

        return lookup.bell();
    }

    /// The nearest bell of the same natural village, so a golem never joins a neighbour village.
    @Nullable
    public static BlockPos findBell(ServerLevel world, BlockPos pos) {
        ChunkPos villageId = NaturalVillage.villageId(world, pos);
        BoundingBox box = NaturalVillage.villageBox(world, pos);

        if (villageId == null || box == null) {
            return null;
        }

        BlockPos nearest = null;
        double nearestSq = Double.MAX_VALUE;
        for (BlockPos bell : poisInBox(world, box, entry -> entry.is(PoiTypes.MEETING))) {
            if (!villageId.equals(NaturalVillage.villageId(world, bell))) {
                continue;
            }

            double distanceSq = bell.distSqr(pos);

            if (distanceSq < nearestSq) {
                nearest = bell;
                nearestSq = distanceSq;
            }
        }
        return nearest;
    }

    /// POIs of the given type over every loaded chunk of the village box, so no chunk loads from disk.
    private static List<BlockPos> poisInBox(
            ServerLevel world,
            BoundingBox box,
            Predicate<Holder<PoiType>> typePredicate
    ) {
        List<BlockPos> found = new ArrayList<>();
        for (int chunkX = box.minX() >> 4; chunkX <= box.maxX() >> 4; chunkX++) {
            for (int chunkZ = box.minZ() >> 4; chunkZ <= box.maxZ() >> 4; chunkZ++) {
                if (world.getChunkSource().getChunkNow(chunkX, chunkZ) == null) {
                    continue;
                }

                world.getPoiManager()
                    .getInChunk(typePredicate, new ChunkPos(chunkX, chunkZ), PoiManager.Occupancy.ANY)
                    .map(PoiRecord::getPos)
                    .forEach(found::add);
            }
        }
        return found;
    }

    private boolean isIdle(long time) {
        return time >= this.housesBuiltAt && time - this.housesBuiltAt > IDLE_TICKS;
    }

    private void refresh(ServerLevel world) {
        long time = world.getGameTime();

        if (time - this.housesBuiltAt >= HOUSE_INTERVAL || time < this.housesBuiltAt) {
            this.buildHouses(world);
            this.housesBuiltAt = time;
        }

        if (time - this.postsBuiltAt >= POST_INTERVAL || time < this.postsBuiltAt) {
            this.assignPosts(world);
            this.postsBuiltAt = time;
        }
    }

    private void buildHouses(ServerLevel world) {
        StructureStart start = NaturalVillage.findStart(world, this.bell);

        if (start == null) {
            return;
        }

        Map<BlockPos, BlockPos> bedByDoor = new LinkedHashMap<>();
        for (BlockPos bed : poisInBox(world, start.getBoundingBox(), entry -> entry.is(PoiTypes.HOME))) {
            StructurePiece house = NaturalVillage.pieceAt(start, bed);
            BlockPos door = house == null ? null : nearestDoor(world, house.getBoundingBox(), bed);

            if (door != null) {
                bedByDoor.putIfAbsent(door, bed);
            }
        }

        List<House> built = new ArrayList<>();
        for (Map.Entry<BlockPos, BlockPos> entry : bedByDoor.entrySet()) {
            BlockPos spot = guardSpot(world, entry.getKey(), entry.getValue());

            if (spot != null) {
                built.add(new House(entry.getKey(), spot));
            }
        }
        built.sort(Comparator.comparingDouble(house -> house.door().distSqr(this.bell)));
        this.houses = built;

        List<BlockPos> path = new ArrayList<>();
        for (House house : built) {
            path.add(house.guardSpot());
        }
        path.sort(Comparator.comparingDouble(spot -> Math.atan2(spot.getZ() - this.bell.getZ(), spot.getX() - this.bell.getX())));
        this.route = path;
    }

    /// A golem keeps its post while it lives. Free posts go to the nearest free golem, the bell first.
    private void assignPosts(ServerLevel world) {
        long time = world.getGameTime();
        this.unreachableUntil.values().removeIf(until -> until <= time);
        BoundingBox villageBox = NaturalVillage.villageBox(world, this.bell);

        if (villageBox == null) {
            return;
        }

        List<IronGolem> golems = world.getEntitiesOfClass(
                IronGolem.class,
                NaturalVillage.searchBox(villageBox),
                golem -> golem.isAlive() && world.isPositionEntityTicking(golem.blockPosition())
                && !this.unreachableUntil.containsKey(golem.getUUID())
                && this.bell.equals(bellOf(world, golem))
        );

        List<BlockPos> allPosts = new ArrayList<>();
        allPosts.add(this.bell);
        for (House house : this.houses) {
            allPosts.add(house.guardSpot());
        }

        Map<UUID, BlockPos> next = new HashMap<>();
        Set<BlockPos> taken = new HashSet<>();
        for (IronGolem golem : golems) {
            BlockPos previous = this.posts.get(golem.getUUID());

            if (previous != null && allPosts.contains(previous) && taken.add(previous)) {
                next.put(golem.getUUID(), previous);
            }
        }
        for (BlockPos post : allPosts) {
            if (taken.contains(post)) {
                continue;
            }

            IronGolem nearest = golems.stream()
                .filter(golem -> !next.containsKey(golem.getUUID()))
                .min(Comparator.comparingDouble(golem -> golem.blockPosition().distSqr(post)))
                .orElse(null);

            if (nearest == null) {
                break;
            }

            next.put(nearest.getUUID(), post);
            taken.add(post);
        }
        this.posts = next;
    }

    @Nullable
    private static BlockPos nearestDoor(ServerLevel world, BoundingBox house, BlockPos bed) {
        BlockPos nearest = null;
        double nearestSq = Double.MAX_VALUE;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = house.minX(); x <= house.maxX(); x++) {
            for (int z = house.minZ(); z <= house.maxZ(); z++) {
                if (world.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) {
                    continue;
                }

                for (int y = house.minY(); y <= house.maxY(); y++) {
                    cursor.set(x, y, z);
                    double distanceSq = cursor.distSqr(bed);

                    if (distanceSq >= nearestSq) {
                        continue;
                    }

                    BlockState state = world.getBlockState(cursor);

                    if (state.is(BlockTags.WOODEN_DOORS) && state.getBlock() instanceof DoorBlock
                        && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER) {
                        nearest = cursor.immutable();
                        nearestSq = distanceSq;
                    }
                }
            }
        }
        return nearest;
    }

    /// Two blocks in front of the door on the side away from the bed, so the doorway stays free.
    @Nullable
    private static BlockPos guardSpot(ServerLevel world, BlockPos door, BlockPos bed) {
        BlockState doorState = world.getBlockState(door);

        if (!(doorState.getBlock() instanceof DoorBlock)) {
            return null;
        }

        Direction facing = doorState.getValue(DoorBlock.FACING);
        Direction out = door.relative(facing).distSqr(bed) >= door.relative(facing.getOpposite())
                .distSqr(bed)
            ? facing : facing.getOpposite();
        for (int step : GUARD_STEPS) {
            BlockPos base = door.relative(out, step);
            for (int dy : new int[]{0, -1, 1}) {
                BlockPos spot = base.above(dy);

                if (isStandable(world, spot)) {
                    return spot;
                }
            }
        }
        return null;
    }

    private static boolean isStandable(ServerLevel world, BlockPos pos) {
        if (world.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) {
            return false;
        }

        return world.getBlockState(pos).getCollisionShape(world, pos).isEmpty()
            && world.getBlockState(pos.above()).getCollisionShape(world, pos.above()).isEmpty()
            && !world.getBlockState(pos.below()).getCollisionShape(world, pos.below()).isEmpty()
            && world.getFluidState(pos).isEmpty() && world.getFluidState(pos.below()).isEmpty();
    }
}
