package com.lion.golempatrol.village;

import net.minecraft.block.BlockState;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import net.minecraft.world.poi.PointOfInterest;
import net.minecraft.world.poi.PointOfInterestStorage;
import net.minecraft.world.poi.PointOfInterestType;
import net.minecraft.world.poi.PointOfInterestTypes;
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

/// A natural village with a bell: its houses, the patrol route past their doors, and the night post of each golem.
public final class Village {
    public enum Phase { DAY, DUSK, NIGHT }

    public record House(BlockPos door, BlockPos guardSpot) {}

    private static final int HOUSE_INTERVAL = 1200;
    private static final int POST_INTERVAL = 100;
    private static final int DOOR_SEARCH = 8;
    private static final int GOLEM_SEARCH_MARGIN_Y = 8;
    private static final int[] GUARD_STEPS = {2, 3, 1};
    private static final long NEVER = Long.MIN_VALUE / 2;

    private static final int BELL_INTERVAL = 100;

    private record BellLookup(@Nullable BlockPos bell, long tick) {}

    private static final Map<ServerWorld, Map<BlockPos, Village>> CACHE = new WeakHashMap<>();
    private static final Map<IronGolemEntity, BellLookup> BELL_BY_GOLEM = new WeakHashMap<>();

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
    public BlockPos postOf(IronGolemEntity golem) {
        return this.posts.get(golem.getUuid());
    }

    /// The post goes to another golem at once. This golem gets no post until the time has passed.
    public void giveUpPost(IronGolemEntity golem, long until) {
        this.unreachableUntil.put(golem.getUuid(), until);
        this.postsBuiltAt = NEVER;
    }

    @Nullable
    public static Phase phase(World world) {
        if (world.getDimension().hasFixedTime()) return null;
        long time = world.getTimeOfDay() % 24000L;
        if (time >= 12000L && time < 13000L) return Phase.DUSK;
        if (time >= 13000L && time < 23000L) return Phase.NIGHT;
        return Phase.DAY;
    }

    /// Null outside a natural village or when the village has no bell.
    @Nullable
    public static Village of(ServerWorld world, IronGolemEntity golem) {
        BlockPos bell = bellOf(world, golem);
        if (bell == null) return null;
        Village village = CACHE.computeIfAbsent(world, w -> new HashMap<>()).computeIfAbsent(bell, Village::new);
        village.refresh(world);
        return village;
    }

    @Nullable
    private static BlockPos bellOf(ServerWorld world, IronGolemEntity golem) {
        long time = world.getTime();
        BellLookup lookup = BELL_BY_GOLEM.get(golem);
        if (lookup == null || time - lookup.tick() >= BELL_INTERVAL || time < lookup.tick()) {
            lookup = new BellLookup(findBell(world, golem.getBlockPos()), time);
            BELL_BY_GOLEM.put(golem, lookup);
        }
        return lookup.bell();
    }

    /// The nearest bell of the same natural village, so a golem never joins a neighbour village.
    @Nullable
    public static BlockPos findBell(ServerWorld world, BlockPos pos) {
        ChunkPos villageId = NaturalVillage.villageId(world, pos);
        BlockBox box = NaturalVillage.villageBox(world, pos);
        if (villageId == null || box == null) return null;
        BlockPos nearest = null;
        double nearestSq = Double.MAX_VALUE;
        for (BlockPos bell : poisInBox(world, box, entry -> entry.matchesKey(PointOfInterestTypes.MEETING))) {
            if (!villageId.equals(NaturalVillage.villageId(world, bell))) continue;
            double distanceSq = bell.getSquaredDistance(pos);
            if (distanceSq < nearestSq) {
                nearest = bell;
                nearestSq = distanceSq;
            }
        }
        return nearest;
    }

    /// POIs of the given type over every loaded chunk of the village box, so no chunk loads from disk.
    private static List<BlockPos> poisInBox(ServerWorld world, BlockBox box, Predicate<RegistryEntry<PointOfInterestType>> typePredicate) {
        List<BlockPos> found = new ArrayList<>();
        for (int chunkX = box.getMinX() >> 4; chunkX <= box.getMaxX() >> 4; chunkX++) {
            for (int chunkZ = box.getMinZ() >> 4; chunkZ <= box.getMaxZ() >> 4; chunkZ++) {
                if (!world.isChunkLoaded(chunkX, chunkZ)) continue;
                world.getPointOfInterestStorage()
                    .getInChunk(typePredicate, new ChunkPos(chunkX, chunkZ), PointOfInterestStorage.OccupationStatus.ANY)
                    .map(PointOfInterest::getPos)
                    .forEach(found::add);
            }
        }
        return found;
    }

    private void refresh(ServerWorld world) {
        long time = world.getTime();
        if (time - this.housesBuiltAt >= HOUSE_INTERVAL || time < this.housesBuiltAt) {
            this.buildHouses(world);
            this.housesBuiltAt = time;
        }
        if (time - this.postsBuiltAt >= POST_INTERVAL || time < this.postsBuiltAt) {
            this.assignPosts(world);
            this.postsBuiltAt = time;
        }
    }

    private void buildHouses(ServerWorld world) {
        ChunkPos villageId = NaturalVillage.villageId(world, this.bell);
        BlockBox box = NaturalVillage.villageBox(world, this.bell);
        if (villageId == null || box == null) return;
        Map<BlockPos, BlockPos> bedByDoor = new LinkedHashMap<>();
        poisInBox(world, box, entry -> entry.matchesKey(PointOfInterestTypes.HOME)).stream()
            .filter(bed -> villageId.equals(NaturalVillage.villageId(world, bed)))
            .forEach(bed -> {
                BlockPos door = nearestDoor(world, bed);
                if (door != null) bedByDoor.putIfAbsent(door, bed);
            });

        List<House> built = new ArrayList<>();
        for (Map.Entry<BlockPos, BlockPos> entry : bedByDoor.entrySet()) {
            BlockPos spot = guardSpot(world, entry.getKey(), entry.getValue());
            if (spot != null) built.add(new House(entry.getKey(), spot));
        }
        built.sort(Comparator.comparingDouble(house -> house.door().getSquaredDistance(this.bell)));
        this.houses = built;

        List<BlockPos> path = new ArrayList<>();
        for (House house : built) path.add(house.guardSpot());
        path.sort(Comparator.comparingDouble(spot -> Math.atan2(spot.getZ() - this.bell.getZ(), spot.getX() - this.bell.getX())));
        this.route = path;
    }

    /// A golem keeps its post while it lives. Free posts go to the nearest free golem, the bell first.
    private void assignPosts(ServerWorld world) {
        long time = world.getTime();
        this.unreachableUntil.values().removeIf(until -> until <= time);
        BlockBox villageBox = NaturalVillage.villageBox(world, this.bell);
        if (villageBox == null) return;
        Box searchBox = Box.from(villageBox).expand(0, GOLEM_SEARCH_MARGIN_Y, 0);
        List<IronGolemEntity> golems = world.getEntitiesByClass(IronGolemEntity.class, searchBox,
            golem -> golem.isAlive() && world.shouldTickEntityAt(golem.getBlockPos())
                && !this.unreachableUntil.containsKey(golem.getUuid())
                && this.bell.equals(bellOf(world, golem)));

        List<BlockPos> allPosts = new ArrayList<>();
        allPosts.add(this.bell);
        for (House house : this.houses) allPosts.add(house.guardSpot());

        Map<UUID, BlockPos> next = new HashMap<>();
        Set<BlockPos> taken = new HashSet<>();
        for (IronGolemEntity golem : golems) {
            BlockPos previous = this.posts.get(golem.getUuid());
            if (previous != null && allPosts.contains(previous) && taken.add(previous)) {
                next.put(golem.getUuid(), previous);
            }
        }
        for (BlockPos post : allPosts) {
            if (taken.contains(post)) continue;
            IronGolemEntity nearest = golems.stream()
                .filter(golem -> !next.containsKey(golem.getUuid()))
                .min(Comparator.comparingDouble(golem -> golem.getBlockPos().getSquaredDistance(post)))
                .orElse(null);
            if (nearest == null) break;
            next.put(nearest.getUuid(), post);
            taken.add(post);
        }
        this.posts = next;
    }

    @Nullable
    private static BlockPos nearestDoor(ServerWorld world, BlockPos bed) {
        BlockPos nearest = null;
        double nearestSq = Double.MAX_VALUE;
        BlockPos.Mutable cursor = new BlockPos.Mutable();
        for (int x = -DOOR_SEARCH; x <= DOOR_SEARCH; x++) {
            for (int z = -DOOR_SEARCH; z <= DOOR_SEARCH; z++) {
                if (!world.isChunkLoaded((bed.getX() + x) >> 4, (bed.getZ() + z) >> 4)) continue;
                for (int y = -3; y <= 3; y++) {
                    cursor.set(bed.getX() + x, bed.getY() + y, bed.getZ() + z);
                    double distanceSq = cursor.getSquaredDistance(bed);
                    if (distanceSq >= nearestSq) continue;
                    BlockState state = world.getBlockState(cursor);
                    if (state.isIn(BlockTags.WOODEN_DOORS) && state.getBlock() instanceof DoorBlock
                        && state.get(DoorBlock.HALF) == DoubleBlockHalf.LOWER) {
                        nearest = cursor.toImmutable();
                        nearestSq = distanceSq;
                    }
                }
            }
        }
        return nearest;
    }

    /// Two blocks in front of the door on the side away from the bed, so the doorway stays free.
    @Nullable
    private static BlockPos guardSpot(ServerWorld world, BlockPos door, BlockPos bed) {
        BlockState doorState = world.getBlockState(door);
        if (!(doorState.getBlock() instanceof DoorBlock)) return null;
        Direction facing = doorState.get(DoorBlock.FACING);
        Direction out = door.offset(facing).getSquaredDistance(bed) >= door.offset(facing.getOpposite()).getSquaredDistance(bed)
            ? facing : facing.getOpposite();
        for (int step : GUARD_STEPS) {
            BlockPos base = door.offset(out, step);
            for (int dy : new int[]{0, -1, 1}) {
                BlockPos spot = base.up(dy);
                if (isStandable(world, spot)) return spot;
            }
        }
        return null;
    }

    private static boolean isStandable(ServerWorld world, BlockPos pos) {
        if (!world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) return false;
        return world.getBlockState(pos).getCollisionShape(world, pos).isEmpty()
            && world.getBlockState(pos.up()).getCollisionShape(world, pos.up()).isEmpty()
            && !world.getBlockState(pos.down()).getCollisionShape(world, pos.down()).isEmpty()
            && world.getFluidState(pos).isEmpty() && world.getFluidState(pos.down()).isEmpty();
    }
}
