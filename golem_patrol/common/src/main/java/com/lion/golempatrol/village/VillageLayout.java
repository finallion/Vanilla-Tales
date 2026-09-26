package com.lion.golempatrol.village;

import net.minecraft.block.BlockState;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.PointOfInterestTypeTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import net.minecraft.world.poi.PointOfInterest;
import net.minecraft.world.poi.PointOfInterestStorage;
import net.minecraft.world.poi.PointOfInterestTypes;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.stream.Collectors;

/// The village a golem patrols: the POI hull around its center and the houses inside it.
public final class VillageLayout {
    private static final int RANGE = 64;
    private static final double RANGE_SQ = (double) RANGE * RANGE;
    private static final int RECOMPUTE_INTERVAL = 1200;
    private static final int HULL_PUSHOUT = 3;
    private static final int HOUSE_CLUSTER_DISTANCE_SQ = 6 * 6;
    private static final int DOOR_SEARCH_RANGE = 8;
    private static final int GUARD_SPOT_PUSHOUT = 2;
    private static final int MAX_HEIGHT_DELTA = 24;

    private static final Map<ServerWorld, Map<Object, VillageLayout>> CACHE = new WeakHashMap<>();

    private final BlockPos center;
    private final boolean hasBell;
    private final List<BlockPos> hull;
    private final List<House> houses;
    private final long computedAtTick;

    private VillageLayout(BlockPos center, boolean hasBell, List<BlockPos> hull, List<House> houses, long computedAtTick) {
        this.center = center;
        this.hasBell = hasBell;
        this.hull = hull;
        this.houses = houses;
        this.computedAtTick = computedAtTick;
    }

    public BlockPos center() {
        return this.center;
    }

    public boolean hasBell() {
        return this.hasBell;
    }

    public List<House> houses() {
        return this.houses;
    }

    public static boolean hasDayCycle(World world) {
        return !world.getDimension().hasFixedTime();
    }

    /// The waypoints of one golem's arc of the hull, in ping-pong walking order.
    public List<BlockPos> sector(int index, int count) {
        if (this.hull.size() < 2) return List.of();
        if (count <= 1) return this.hull;
        double width = (Math.PI * 2) / count;
        double start = index * width;
        double end = start + width;
        List<BlockPos> selected = new ArrayList<>();
        for (BlockPos vertex : this.hull) {
            double angle = angleAround(vertex, this.center);
            if (angle >= start && angle < end) selected.add(vertex);
        }
        if (selected.size() >= 2) return selected;
        double middle = start + width / 2.0;
        return this.hull.stream()
            .sorted(Comparator.comparingDouble(vertex -> angularDistance(angleAround(vertex, this.center), middle)))
            .limit(2)
            .collect(Collectors.toList());
    }

    public static List<IronGolemEntity> golemsInVillage(ServerWorld world, BlockPos center) {
        List<IronGolemEntity> golems = world.getEntitiesByClass(IronGolemEntity.class, new Box(center).expand(RANGE),
            golem -> golem.getBlockPos().getSquaredDistance(center) <= RANGE_SQ);
        golems.sort(Comparator.comparing(IronGolemEntity::getUuid));
        return golems;
    }

    /// A plain point-of-interest lookup, without building the hull or the houses.
    /// Returns null instead of searching when a chunk in range is not loaded.
    @Nullable
    public static BlockPos findBell(ServerWorld world, BlockPos pos) {
        if (!allChunksLoaded(world, pos, RANGE)) return null;
        return world.getPointOfInterestStorage()
            .getNearestPosition(entry -> entry.matchesKey(PointOfInterestTypes.MEETING), pos, RANGE, PointOfInterestStorage.OccupationStatus.ANY)
            .orElse(null);
    }

    @Nullable
    public static VillageLayout forGolem(ServerWorld world, IronGolemEntity golem) {
        return forGolem(world, golem, findBell(world, golem.getBlockPos()));
    }

    /// Null when a chunk in range is not loaded and no fresh cache exists.
    @Nullable
    public static VillageLayout forGolem(ServerWorld world, IronGolemEntity golem, @Nullable BlockPos bellPos) {
        BlockPos golemPos = golem.getBlockPos();
        BlockPos center = bellPos != null ? bellPos : golemPos;
        Object key = bellPos != null ? bellPos : golem.getUuid();

        VillageLayout existing = get(world, key);
        long age = existing != null ? world.getTime() - existing.computedAtTick : Long.MAX_VALUE;
        if (existing != null && age >= 0 && age < RECOMPUTE_INTERVAL) {
            return existing;
        }
        if (!allChunksLoaded(world, center, RANGE)) return existing;

        VillageLayout layout = compute(world, center, bellPos != null);
        put(world, key, layout);
        return layout;
    }

    /// Matches the chunk ring PointOfInterestStorage#getInSquare scans around the centre chunk.
    private static boolean allChunksLoaded(ServerWorld world, BlockPos center, int radius) {
        int centerChunkX = ChunkSectionPos.getSectionCoord(center.getX());
        int centerChunkZ = ChunkSectionPos.getSectionCoord(center.getZ());
        int ringRadius = Math.floorDiv(radius, 16) + 1;
        for (int x = centerChunkX - ringRadius; x <= centerChunkX + ringRadius; x++) {
            for (int z = centerChunkZ - ringRadius; z <= centerChunkZ + ringRadius; z++) {
                if (!world.isChunkLoaded(x, z)) return false;
            }
        }
        return true;
    }

    private static VillageLayout get(ServerWorld world, Object key) {
        Map<Object, VillageLayout> perWorld = CACHE.get(world);
        return perWorld != null ? perWorld.get(key) : null;
    }

    private static void put(ServerWorld world, Object key, VillageLayout layout) {
        Map<Object, VillageLayout> perWorld = CACHE.computeIfAbsent(world, w -> new HashMap<>());
        perWorld.entrySet().removeIf(entry -> {
            long age = layout.computedAtTick - entry.getValue().computedAtTick;
            return age < 0 || age > RECOMPUTE_INTERVAL * 2L;
        });
        perWorld.put(key, layout);
    }

    private static VillageLayout compute(ServerWorld world, BlockPos center, boolean hasBell) {
        List<PointOfInterest> pois = world.getPointOfInterestStorage()
            .getInCircle(entry -> entry.matchesKey(PointOfInterestTypes.HOME)
                    || entry.matchesKey(PointOfInterestTypes.MEETING)
                    || entry.isIn(PointOfInterestTypeTags.ACQUIRABLE_JOB_SITE),
                center, RANGE, PointOfInterestStorage.OccupationStatus.ANY)
            .collect(Collectors.toList());

        List<BlockPos> hull = buildHull(world, center, pois.stream().map(PointOfInterest::getPos).collect(Collectors.toList()));
        List<BlockPos> beds = pois.stream()
            .filter(poi -> poi.getType().matchesKey(PointOfInterestTypes.HOME))
            .map(PointOfInterest::getPos)
            .filter(bed -> NaturalVillage.isInside(world, bed))
            .collect(Collectors.toList());
        List<House> houses = buildHouses(world, beds);
        return new VillageLayout(center, hasBell, hull, houses, world.getTime());
    }

    private static List<BlockPos> buildHull(ServerWorld world, BlockPos center, List<BlockPos> points) {
        List<BlockPos> hull = convexHull(points);
        List<BlockPos> pushed = new ArrayList<>(hull.size());
        for (BlockPos vertex : hull) {
            BlockPos standable = standableTowards(world, vertex, center, HULL_PUSHOUT);
            if (standable != null) pushed.add(standable);
        }
        pushed.sort(Comparator.comparingDouble(v -> angleAround(v, center)));
        return pushed;
    }

    /// The nearest dry, village-level surface spot on the way from a point towards or away from a reference,
    /// tried at decreasing distance down to the point itself.
    @Nullable
    private static BlockPos standableTowards(ServerWorld world, BlockPos from, BlockPos reference, int maxPushout) {
        double dx = from.getX() - reference.getX();
        double dz = from.getZ() - reference.getZ();
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 1.0E-6) {
            dx = 1.0;
            dz = 0.0;
            length = 1.0;
        }
        for (int pushout = maxPushout; pushout >= 0; pushout--) {
            int x = from.getX() + (int) Math.round(dx / length * pushout);
            int z = from.getZ() + (int) Math.round(dz / length * pushout);
            if (!isChunkLoaded(world, x, z)) continue;
            BlockPos top = world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
            if (Math.abs(top.getY() - reference.getY()) > MAX_HEIGHT_DELTA) continue;
            if (isWater(world, top)) continue;
            return top;
        }
        return null;
    }

    private static boolean isWater(ServerWorld world, BlockPos surface) {
        return !world.getFluidState(surface).isEmpty() || !world.getFluidState(surface.down()).isEmpty();
    }

    /// Monotone chain hull of the POI positions, flattened onto the X/Z plane.
    private static List<BlockPos> convexHull(List<BlockPos> points) {
        List<BlockPos> unique = points.stream().distinct()
            .sorted(Comparator.<BlockPos>comparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ))
            .collect(Collectors.toList());
        if (unique.size() < 3) return unique;

        List<BlockPos> lower = new ArrayList<>();
        for (BlockPos p : unique) {
            while (lower.size() >= 2 && cross(lower.get(lower.size() - 2), lower.get(lower.size() - 1), p) <= 0) {
                lower.remove(lower.size() - 1);
            }
            lower.add(p);
        }

        List<BlockPos> upper = new ArrayList<>();
        for (int i = unique.size() - 1; i >= 0; i--) {
            BlockPos p = unique.get(i);
            while (upper.size() >= 2 && cross(upper.get(upper.size() - 2), upper.get(upper.size() - 1), p) <= 0) {
                upper.remove(upper.size() - 1);
            }
            upper.add(p);
        }

        lower.remove(lower.size() - 1);
        upper.remove(upper.size() - 1);
        lower.addAll(upper);
        return lower;
    }

    private static long cross(BlockPos o, BlockPos a, BlockPos b) {
        long abx = (long) a.getX() - o.getX();
        long abz = (long) a.getZ() - o.getZ();
        long acx = (long) b.getX() - o.getX();
        long acz = (long) b.getZ() - o.getZ();
        return abx * acz - abz * acx;
    }

    private static double angleAround(BlockPos pos, BlockPos center) {
        double angle = Math.atan2(pos.getZ() - center.getZ(), pos.getX() - center.getX());
        return angle < 0 ? angle + Math.PI * 2 : angle;
    }

    private static double angularDistance(double a, double b) {
        double diff = Math.abs(a - b) % (Math.PI * 2);
        return Math.min(diff, Math.PI * 2 - diff);
    }

    private static List<House> buildHouses(ServerWorld world, List<BlockPos> beds) {
        int n = beds.size();
        int[] parent = new int[n];
        for (int i = 0; i < n; i++) parent[i] = i;
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                if (beds.get(i).getSquaredDistance(beds.get(j)) <= HOUSE_CLUSTER_DISTANCE_SQ) {
                    union(parent, i, j);
                }
            }
        }

        Map<Integer, List<BlockPos>> clusters = new HashMap<>();
        for (int i = 0; i < n; i++) {
            clusters.computeIfAbsent(find(parent, i), key -> new ArrayList<>()).add(beds.get(i));
        }

        List<House> houses = new ArrayList<>();
        for (List<BlockPos> cluster : clusters.values()) {
            long sumX = 0;
            long sumY = 0;
            long sumZ = 0;
            for (BlockPos bed : cluster) {
                sumX += bed.getX();
                sumY += bed.getY();
                sumZ += bed.getZ();
            }
            BlockPos centroid = new BlockPos((int) (sumX / cluster.size()), (int) (sumY / cluster.size()), (int) (sumZ / cluster.size()));
            BlockPos door = findDoor(world, centroid);
            BlockPos guardSpot = guardSpot(world, centroid, door);
            houses.add(new House(centroid, cluster.size(), door, guardSpot));
        }

        houses.sort(Comparator.comparingInt(House::bedCount).reversed());
        return houses;
    }

    private static BlockPos findDoor(ServerWorld world, BlockPos centroid) {
        BlockPos nearest = null;
        double nearestDistanceSq = Double.MAX_VALUE;
        BlockPos.Mutable cursor = new BlockPos.Mutable();
        for (int x = -DOOR_SEARCH_RANGE; x <= DOOR_SEARCH_RANGE; x++) {
            for (int z = -DOOR_SEARCH_RANGE; z <= DOOR_SEARCH_RANGE; z++) {
                int worldX = centroid.getX() + x;
                int worldZ = centroid.getZ() + z;
                if (!isChunkLoaded(world, worldX, worldZ)) continue;
                for (int y = -DOOR_SEARCH_RANGE; y <= DOOR_SEARCH_RANGE; y++) {
                    cursor.set(worldX, centroid.getY() + y, worldZ);
                    double distanceSq = cursor.getSquaredDistance(centroid);
                    if (distanceSq > (double) DOOR_SEARCH_RANGE * DOOR_SEARCH_RANGE || distanceSq >= nearestDistanceSq) continue;
                    BlockState state = world.getBlockState(cursor);
                    if (!state.isIn(BlockTags.WOODEN_DOORS) || !state.contains(DoorBlock.HALF)
                        || state.get(DoorBlock.HALF) != DoubleBlockHalf.LOWER) continue;
                    nearest = cursor.toImmutable();
                    nearestDistanceSq = distanceSq;
                }
            }
        }
        return nearest;
    }

    private static boolean isChunkLoaded(ServerWorld world, int x, int z) {
        return world.isChunkLoaded(ChunkSectionPos.getSectionCoord(x), ChunkSectionPos.getSectionCoord(z));
    }

    private static BlockPos guardSpot(ServerWorld world, BlockPos centroid, @Nullable BlockPos door) {
        if (door == null) return centroid;
        double dx = door.getX() - centroid.getX();
        double dz = door.getZ() - centroid.getZ();
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 1.0E-6) {
            dx = 1.0;
            dz = 0.0;
            length = 1.0;
        }
        for (int pushout = GUARD_SPOT_PUSHOUT; pushout >= 0; pushout--) {
            int x = door.getX() + (int) Math.round(dx / length * pushout);
            int z = door.getZ() + (int) Math.round(dz / length * pushout);
            BlockPos spot = new BlockPos(x, door.getY(), z);
            if (!isWater(world, spot)) return spot;
        }
        return door;
    }

    private static int find(int[] parent, int i) {
        while (parent[i] != i) {
            parent[i] = parent[parent[i]];
            i = parent[i];
        }
        return i;
    }

    private static void union(int[] parent, int a, int b) {
        int rootA = find(parent, a);
        int rootB = find(parent, b);
        if (rootA != rootB) parent[rootA] = rootB;
    }
}
