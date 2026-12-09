package com.lion.newtenants.site;

import com.lion.newtenants.NewTenants;
import com.lion.newtenants.tenant.Doorways;
import com.lion.newtenants.tenant.Interior;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/// Lights each room so that no walkable cell stays at block light 0.
/// The light engine updates later, so a walk over clear cells predicts the new light.
final class RoomLights {
    private static final int ROOM_WIDTH = 5;
    private static final int PAIR = 2;
    private static final int CHANDELIER_CHAIN = 2;
    private static final int HANGING_CHAIN = 1;
    private static final int HANGING_PER_ROOM = 2;
    private static final int HANGING_PER_FLOOR = 6;
    private static final int HEAD_ROOM = 2;
    private static final int CEILING_SCAN = 24;
    private static final int FRONT_REACH = 3;
    private static final int FRONT_BELOW = 2;
    private static final int FLANK_REACH = 3;
    private static final int MIN_CARPET_GAIN = 8;
    private static final int CARPET_SPACING = 6;
    private static final int GLOWSTONE = 0;
    private static final int CANDLES = 1;
    private static final int CHANDELIER = 2;
    private static final int OPENING_POSTS = 3;
    private static final int OTHER_POSTS = 4;
    private static final int HANGING = 5;
    private static final int FLOOR = 6;
    private static final String[] KIND_NAMES = {
            "glowstone", "candles", "chandelier lanterns", "posts at openings", "other wall posts", "hanging", "floor lanterns"
    };
    private static final Direction[] DIRECTIONS = Direction.values();
    private static final TagKey<Block> LIT_CARPETS = tag("lit_carpets");
    private static final TagKey<Block> CARPET_LIGHT_FLOORS = tag("carpet_light_floors");
    private static final TagKey<Block> CANDLE_TABLES = tag("candle_tables");
    private static final BlockState FLOOR_LIGHT = Blocks.GLOWSTONE.defaultBlockState();
    private static final BlockState CANDLE = Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true);
    private static final int LANTERN_LIGHT = Blocks.LANTERN.defaultBlockState().getLightEmission();
    // MansionFace writes these blocks into the journal.
    private static final Set<Block> FACE = Set.of(Blocks.DYED_TERRACOTTA.white(), Blocks.TERRACOTTA, Blocks.WOOL.black());

    private final ServerLevel world;
    private final SiteRecord record;
    private final BoundingBox bounds;
    private final InteriorLights tools;
    private final List<BoundingBox> boxes;
    private final List<RoomLighting> lighting;
    private final LongSet face = new LongOpenHashSet();
    private final LongSet targets = new LongOpenHashSet();
    private final LongSet dark = new LongOpenHashSet();
    private final LongSet carpetSpots = new LongLinkedOpenHashSet();
    private final Long2BooleanOpenHashMap clear = new Long2BooleanOpenHashMap();
    private final List<BlockPos> floorLights = new ArrayList<>();
    private final Int2ObjectOpenHashMap<Long2ObjectOpenHashMap<LongSet>> reachMemo = new Int2ObjectOpenHashMap<>();
    private final Int2IntOpenHashMap hangingByFloor = new Int2IntOpenHashMap();
    private final int[] counts = new int[KIND_NAMES.length];
    private int lightCount;

    private RoomLights(Site site, SiteRecord record, List<StructurePiece> pieces) {
        this.world = site.world();
        this.record = record;
        this.bounds = site.bounds();
        this.tools = new InteriorLights(site, record);
        this.boxes = pieces.stream()
                .map(StructurePiece::getBoundingBox)
                .toList();
        this.lighting = site.story().roomLighting(site);
        for (BlockPos pos : record.changes.changedPositions(world)) {
            BlockState state = world.getBlockState(pos);

            if (FACE.contains(state.getBlock())) {
                face.add(pos.asLong());
            }

            if (state.is(Blocks.GLOWSTONE)) {
                floorLights.add(pos.immutable());
            }
        }

        countPlacedHanging();
    }

    private void countPlacedHanging() {
        for (BlockPos pos : record.lights) {
            if (!Interior.isLoaded(world, pos) || !Interior.isLoaded(world, pos.above(HANGING_CHAIN + 1))) {
                continue;
            }

            BlockState state = world.getBlockState(pos);

            if (!state.is(Blocks.LANTERN)
                    || !state.getValue(LanternBlock.HANGING)
                    || world.getBlockState(pos.above(HANGING_CHAIN + 1)).is(Blocks.IRON_CHAIN)) {
                continue;
            }

            for (BoundingBox box : boxes) {
                if (isRoom(box) && box.isInside(pos)) {
                    hangingByFloor.addTo(box.minY(), 1);
                    break;
                }
            }
        }
    }

    static boolean lightPieces(Site site, SiteRecord record) {
        long start = System.nanoTime();
        List<StructurePiece> pieces = site.start().getPieces();
        List<Integer> pending = new ArrayList<>();
        List<Room> rooms = new ArrayList<>();
        RoomLights built = null;
        for (int i = 0; i < pieces.size() && rooms.size() < InteriorLights.PIECES_PER_CHECK; i++) {
            BoundingBox box = pieces.get(i).getBoundingBox();

            if (record.litPieces.contains(i) || !Interior.isLoaded(site.world(), box.inflatedBy(1))) {
                continue;
            }

            if (built == null) {
                built = new RoomLights(site, record, pieces);
            }

            Room room = built.room(i);
            pending.add(i);

            if (!room.own().isEmpty()) {
                rooms.add(room);
            }
        }

        if (built == null) {
            return false;
        }

        RoomLights lights = built;
        rooms.sort(Comparator.comparing(room -> !room.isRoom()));
        lights.placeCarpetLights();
        rooms.forEach(lights::placeCandles);
        rooms.forEach(lights::placeChandelier);
        rooms.forEach(room -> lights.placeWallPosts(room, true));
        rooms.forEach(room -> lights.placeWallPosts(room, false));
        rooms.forEach(lights::placeHanging);
        rooms.forEach(lights::placeStanding);
        record.litPieces.addAll(pending);
        long millis = (System.nanoTime() - start) / 1_000_000L;
        NewTenants.LOGGER.debug(
                "room lights {}: {} of {} pieces unlit, {} lit with work, {} lights, {} dark cells left, {} ms, {}",
                site.structureId(),
                pieces.size() - record.litPieces.size(),
                pieces.size(),
                rooms.size(),
                lights.lightCount,
                lights.dark.size(),
                millis,
                lights.countSummary()
        );
        return true;
    }

    private String countSummary() {
        StringBuilder summary = new StringBuilder();
        for (int i = 0; i < KIND_NAMES.length; i++) {
            if (i > 0) {
                summary.append(", ");
            }

            summary.append(KIND_NAMES[i]).append(' ').append(counts[i]);
        }
        return summary.toString();
    }

    private Room room(int index) {
        BoundingBox box = boxes.get(index);
        LongList cells = new LongArrayList();
        for (BlockPos pos : (Iterable<BlockPos>) BlockPos.betweenClosedStream(box)::iterator) {
            if (isCarpetLightSpot(pos)) {
                carpetSpots.add(BlockPos.offset(pos.asLong(), Direction.DOWN));
            }

            if (isTarget(pos)) {
                cells.add(pos.asLong());
                addTarget(pos);
            }
        }

        LongSet own = new LongOpenHashSet(cells);

        if (isRoom(box)) {
            BoundingBox ring = new BoundingBox(
                    box.minX() - 1,
                    box.minY(),
                    box.minZ() - 1,
                    box.maxX() + 1,
                    box.maxY(),
                    box.maxZ() + 1
            );
            for (BlockPos pos : (Iterable<BlockPos>) BlockPos.betweenClosedStream(ring)::iterator) {
                if (!box.isInside(pos) && isTarget(pos) && isRingCell(box, pos)) {
                    own.add(pos.asLong());
                    addTarget(pos);
                }
            }
        }

        List<BoundingBox> neighbors = boxes.stream()
                .filter(other -> other != box && other.intersects(box))
                .toList();
        RoomLighting kind = index < lighting.size() ? lighting.get(index) : RoomLighting.WALL_ONLY;
        return new Room(box, kind, mirrorsX(box, cells), neighbors, cells, own);
    }

    private boolean isTarget(BlockPos pos) {
        return Interior.isWalkable(world, pos) && tools.isEnclosed(pos);
    }

    private void addTarget(BlockPos pos) {
        long cell = pos.asLong();

        if (targets.add(cell) && world.getBrightness(LightLayer.BLOCK, pos) == 0) {
            dark.add(cell);
        }
    }

    private boolean isRingCell(BoundingBox box, BlockPos pos) {
        boolean inPiece = false;
        for (BoundingBox other : boxes) {
            if (other == box || !other.isInside(pos)) {
                continue;
            }

            if (isRoom(other)) {
                return false;
            }

            inPiece = true;
        }
        return inPiece;
    }

    private static boolean isRoom(BoundingBox box) {
        return box.getXSpan() >= ROOM_WIDTH && box.getZSpan() >= ROOM_WIDTH;
    }

    private static boolean mirrorsX(BoundingBox box, LongList cells) {
        LongSet set = new LongOpenHashSet(cells);
        int centerX = box.minX() + box.maxX();
        int centerZ = box.minZ() + box.maxZ();
        int alongX = 0;
        int alongZ = 0;
        for (int i = 0; i < cells.size(); i++) {
            BlockPos pos = BlockPos.of(cells.getLong(i));

            if (set.contains(BlockPos.asLong(centerX - pos.getX(), pos.getY(), pos.getZ()))) {
                alongX++;
            }

            if (set.contains(BlockPos.asLong(pos.getX(), pos.getY(), centerZ - pos.getZ()))) {
                alongZ++;
            }
        }

        if (alongX != alongZ) {
            return alongX > alongZ;
        }

        return box.getZSpan() >= box.getXSpan();
    }

    /// Glowstone sits on a full block under a carpet run, so no face of it shows.
    private boolean isCarpetLightSpot(BlockPos pos) {
        if (!world.getBlockState(pos).is(LIT_CARPETS)) {
            return false;
        }

        BlockPos carpet = pos.immutable();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (!world.getBlockState(carpet.relative(side)).is(LIT_CARPETS)) {
                return false;
            }
        }

        BlockPos floor = carpet.below();
        BlockPos below = floor.below();
        return world.getBlockState(floor).is(CARPET_LIGHT_FLOORS)
                && !record.changes.contains(floor)
                && Interior.isLoaded(world, below)
                && world.getBlockState(below).isSolidRender()
                && !isInFront(floor);
    }

    private void placeCarpetLights() {
        List<BlockPos> spots = new ArrayList<>();
        LongIterator iterator = carpetSpots.iterator();
        while (iterator.hasNext()) {
            spots.add(BlockPos.of(iterator.nextLong()));
        }

        int light = FLOOR_LIGHT.getLightEmission();
        ToIntFunction<BlockPos> score = floor -> gain(reach(floor, light), null);
        placeGreedy(spots, score, MIN_CARPET_GAIN, this::placeFloorLight, () -> !dark.isEmpty());
    }

    private boolean placeFloorLight(BlockPos floor) {
        boolean crowded = floorLights.stream()
                .anyMatch(other -> other.closerThan(floor, CARPET_SPACING));

        if (crowded) {
            return false;
        }

        record.changes.set(world, floor, FLOOR_LIGHT);
        floorLights.add(floor);
        lightCount++;
        counts[GLOWSTONE]++;
        markLit(reach(floor, FLOOR_LIGHT.getLightEmission()));
        return true;
    }

    private void placeCandles(Room room) {
        if (!room.isRoom()) {
            return;
        }

        LongSet seen = new LongOpenHashSet();
        for (int i = 0; i < room.cells().size(); i++) {
            BlockPos top = BlockPos.of(room.cells().getLong(i));

            if (!seen.contains(top.asLong()) && isTableTop(top)) {
                placeCandle(middle(table(top, seen)));
            }
        }
    }

    private boolean isTableTop(BlockPos top) {
        BlockPos table = top.below();
        BlockPos floor = table.below();
        BlockState state = world.getBlockState(table);

        if (!state.is(CANDLE_TABLES)
                || !state.isFaceSturdy(world, table, Direction.UP)
                || !world.getBlockState(top).isAir()
                || !world.getBlockState(floor).isFaceSturdy(world, floor, Direction.UP)) {
            return false;
        }

        boolean besideFloor = false;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (world.getBlockState(top.relative(side)).is(CANDLE_TABLES)) {
                return false;
            }

            besideFloor |= targets.contains(table.relative(side).asLong());
        }
        return besideFloor;
    }

    private List<BlockPos> table(BlockPos first, LongSet seen) {
        List<BlockPos> tops = new ArrayList<>();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        seen.add(first.asLong());
        queue.enqueue(first.asLong());
        while (!queue.isEmpty()) {
            BlockPos top = BlockPos.of(queue.dequeueLong());
            tops.add(top);
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos next = top.relative(side);

                if (!seen.contains(next.asLong()) && targets.contains(next.asLong()) && isTableTop(next)) {
                    seen.add(next.asLong());
                    queue.enqueue(next.asLong());
                }
            }
        }
        return tops;
    }

    private static BlockPos middle(List<BlockPos> tops) {
        double x = tops.stream()
                .mapToInt(BlockPos::getX)
                .average()
                .orElse(0);
        double z = tops.stream()
                .mapToInt(BlockPos::getZ)
                .average()
                .orElse(0);
        return tops.stream()
                .min(Comparator.comparingDouble(top -> Math.abs(top.getX() - x) + Math.abs(top.getZ() - z)))
                .orElse(tops.get(0));
    }

    private void placeCandle(BlockPos top) {
        if (!CANDLE.canSurvive(world, top) || isInFront(top)) {
            return;
        }

        record.changes.set(world, top, CANDLE);
        lightCount++;
        counts[CANDLES]++;
        markLit(reach(top, CANDLE.getLightEmission()));
    }

    private void placeChandelier(Room room) {
        if (room.lighting() != RoomLighting.CHANDELIER || !hasDark(room) || hasFace(room.box())) {
            return;
        }

        int[] xs = aroundCenter(room.box().minX(), room.box().maxX());
        int[] zs = aroundCenter(room.box().minZ(), room.box().maxZ());
        int ceiling = Integer.MIN_VALUE;
        int floor = Integer.MIN_VALUE;
        for (int x : xs) {
            for (int z : zs) {
                int walk = lowestCell(room, x, z);

                if (walk == Integer.MIN_VALUE) {
                    return;
                }

                int top = ceiling(new BlockPos(x, walk, z));

                if (ceiling != Integer.MIN_VALUE && top != ceiling) {
                    return;
                }

                ceiling = top;
                floor = Math.max(floor, walk);
            }
        }

        int lanternY = ceiling - 1 - CHANDELIER_CHAIN;

        if (lanternY < floor + HEAD_ROOM) {
            return;
        }

        List<BlockPos> cluster = new ArrayList<>();
        for (int x : xs) {
            for (int z : zs) {
                BlockPos lantern = new BlockPos(x, lanternY, z);

                if (!isLanternSpot(room, lantern) || tools.hangChain(lantern) != CHANDELIER_CHAIN) {
                    return;
                }

                cluster.add(lantern);
            }
        }

        Group group = new Group(cluster, tools::placeHanging);

        if (gain(group, room) > 0) {
            placeGroup(group, CHANDELIER);
        }
    }

    private static int[] aroundCenter(int min, int max) {
        int low = Math.floorDiv(min + max - 1, 2);
        return new int[]{low, min + max - low};
    }

    private int lowestCell(Room room, int x, int z) {
        for (int y = room.box().minY(); y <= room.box().maxY(); y++) {
            if (targets.contains(BlockPos.asLong(x, y, z))) {
                return y;
            }
        }
        return Integer.MIN_VALUE;
    }

    private int ceiling(BlockPos pos) {
        BlockPos.MutableBlockPos cursor = pos.mutable();
        for (int i = 0; i < CEILING_SCAN; i++) {
            cursor.move(Direction.UP);

            if (!tools.isPassable(cursor.asLong())) {
                return cursor.getY();
            }
        }
        return Integer.MAX_VALUE;
    }

    private void placeWallPosts(Room room, boolean besideOpenings) {
        if (!hasDark(room)) {
            return;
        }

        List<Group> groups = new ArrayList<>();
        LongSet done = new LongOpenHashSet();
        for (int i = 0; i < room.cells().size(); i++) {
            BlockPos post = BlockPos.of(room.cells().getLong(i));
            BlockPos partner = room.mirror(post);

            if (post.equals(partner)
                    || !done.add(Math.min(post.asLong(), partner.asLong()))
                    || !isPostSpot(room, post)
                    || !isPostSpot(room, partner)) {
                continue;
            }

            if (besideOpenings && !isBesideOpening(post) && !isBesideOpening(partner)) {
                continue;
            }

            groups.add(group(post.above(), partner.above(), tools::placePost));
        }
        placeInRoom(room, groups, besideOpenings ? OPENING_POSTS : OTHER_POSTS);
    }

    private boolean isPostSpot(Room room, BlockPos post) {
        return tools.canPostAt(post) && isLanternSpot(room, post.above());
    }

    /// A door or a window lies near, or a doorway opens a few cells along the wall.
    private boolean isBesideOpening(BlockPos post) {
        for (int dx = -FLANK_REACH; dx <= FLANK_REACH; dx++) {
            for (int dz = -FLANK_REACH; dz <= FLANK_REACH; dz++) {
                for (int dy = 0; dy <= FLANK_REACH; dy++) {
                    BlockPos pos = post.offset(dx, dy, dz);

                    if (Interior.isLoaded(world, pos) && isOpening(world.getBlockState(pos))) {
                        return true;
                    }
                }
            }
        }

        for (Direction side : Direction.Plane.HORIZONTAL) {
            for (int step = 1; step <= FLANK_REACH; step++) {
                BlockPos cell = post.relative(side, step);

                if (targets.contains(cell.asLong()) && Doorways.isNearPassage(world, cell)) {
                    return true;
                }
            }
        }
        return false;
    }

    private void placeHanging(Room room) {
        if (room.lighting() != RoomLighting.HANGING || !room.isRoom() || !hasDark(room) || hasFace(room.box())) {
            return;
        }

        List<Group> groups = new ArrayList<>();
        LongSet done = new LongOpenHashSet();
        for (BlockPos pos : (Iterable<BlockPos>) BlockPos.betweenClosedStream(room.box())::iterator) {
            BlockPos lantern = pos.immutable();
            BlockPos partner = room.mirror(lantern);

            if (done.add(Math.min(lantern.asLong(), partner.asLong()))
                    && isHangingSpot(room, lantern)
                    && isHangingSpot(room, partner)) {
                groups.add(group(lantern, partner, tools::placeHanging));
            }
        }

        // Rooms of one floor share the lowest Y of their piece box.
        int floor = room.box().minY();
        int limit = Math.min(hangingByFloor.get(floor) + HANGING_PER_ROOM, HANGING_PER_FLOOR);
        placeGreedy(
                groups,
                group -> perLantern(group, room),
                1,
                group -> placeHangingGroup(group, floor, limit),
                () -> hasDark(room) && hangingByFloor.get(floor) < limit
        );
    }

    private boolean placeHangingGroup(Group group, int floor, int limit) {
        int size = group.lanterns().size();

        if (hangingByFloor.get(floor) + size > limit || !placeGroup(group, HANGING)) {
            return false;
        }

        hangingByFloor.addTo(floor, size);
        return true;
    }

    private boolean isHangingSpot(Room room, BlockPos lantern) {
        return !tools.isPassable(lantern.above(HANGING_CHAIN + 1).asLong())
                && tools.isPassable(lantern.below().asLong())
                && tools.isPassable(lantern.below(HEAD_ROOM).asLong())
                && tools.hangChain(lantern) == HANGING_CHAIN
                && isLanternSpot(room, lantern);
    }

    private void placeStanding(Room room) {
        if (!hasDark(room)) {
            return;
        }

        List<Group> groups = new ArrayList<>();
        LongSet done = new LongOpenHashSet();
        for (int i = 0; i < room.cells().size(); i++) {
            BlockPos lantern = BlockPos.of(room.cells().getLong(i));
            BlockPos partner = room.mirror(lantern);

            if (!done.add(Math.min(lantern.asLong(), partner.asLong()))) {
                continue;
            }

            int kind = standingKind(room, lantern);

            if (kind != InteriorLights.NONE && standingKind(room, partner) == kind) {
                groups.add(group(lantern, partner, pos -> tools.place(pos, kind)));
            }
        }
        placeInRoom(room, groups, FLOOR);
    }

    private int standingKind(Room room, BlockPos lantern) {
        if (tools.isPassable(lantern.below().asLong())
                || Doorways.isNearPassage(world, lantern)
                || !isLanternSpot(room, lantern)) {
            return InteriorLights.NONE;
        }

        return tools.kind(lantern);
    }

    private static Group group(BlockPos lantern, BlockPos partner, Function<BlockPos, InteriorLights.Placed> placer) {
        return new Group(lantern.equals(partner) ? List.of(lantern) : List.of(lantern, partner), placer);
    }

    private void placeInRoom(Room room, List<Group> groups, int kind) {
        placeGreedy(groups, group -> perLantern(group, room), 1, group -> placeGroup(group, kind), () -> hasDark(room));
    }

    /// One light on the mirror line beats a pair that lights the same cells.
    private int perLantern(Group group, Room room) {
        return gain(group, room) * PAIR / group.lanterns().size();
    }

    /// A gain only falls when other lights go in, so the top option is scored again before it is placed.
    private <T> void placeGreedy(
            List<T> options,
            ToIntFunction<T> gain,
            int minGain,
            Predicate<T> place,
            BooleanSupplier active
    ) {
        Comparator<Scored<T>> byGain = Comparator.comparingInt(scored -> -scored.gain());
        PriorityQueue<Scored<T>> queue = new PriorityQueue<>(byGain.thenComparingInt(Scored::order));
        for (int i = 0; i < options.size(); i++) {
            int score = gain.applyAsInt(options.get(i));

            if (score >= minGain) {
                queue.add(new Scored<>(options.get(i), score, i));
            }
        }

        while (!queue.isEmpty() && active.getAsBoolean()) {
            Scored<T> top = queue.poll();
            int score = gain.applyAsInt(top.option());

            if (score < minGain) {
                continue;
            }

            if (!queue.isEmpty() && score < queue.peek().gain()) {
                queue.add(new Scored<>(top.option(), score, top.order()));
                continue;
            }

            place.test(top.option());
        }
    }

    private int gain(Group group, Room room) {
        LongSet reached = new LongOpenHashSet();
        for (BlockPos lantern : group.lanterns()) {
            reached.addAll(reach(lantern, LANTERN_LIGHT));
        }
        return gain(reached, room.own());
    }

    private int gain(LongSet reached, @Nullable LongSet scope) {
        int gain = 0;
        LongIterator iterator = reached.iterator();
        while (iterator.hasNext()) {
            long cell = iterator.nextLong();

            if (dark.contains(cell) && (scope == null || scope.contains(cell))) {
                gain++;
            }
        }
        return gain;
    }

    private boolean placeGroup(Group group, int kind) {
        List<InteriorLights.Placed> placed = new ArrayList<>();
        for (BlockPos lantern : group.lanterns()) {
            InteriorLights.Placed light = group.placer().apply(lantern);

            if (light == null) {
                for (int i = placed.size() - 1; i >= 0; i--) {
                    tools.undo(placed.get(i));
                }
                return false;
            }

            placed.add(light);
        }

        lightCount += placed.size();
        counts[kind] += placed.size();
        for (InteriorLights.Placed light : placed) {
            markLit(reach(light.lantern(), LANTERN_LIGHT));
        }
        return true;
    }

    private LongSet reach(BlockPos source, int luminance) {
        Long2ObjectOpenHashMap<LongSet> memo = reachMemo.computeIfAbsent(luminance, key -> new Long2ObjectOpenHashMap<>());
        LongSet cached = memo.get(source.asLong());

        if (cached != null) {
            return cached;
        }

        LongSet seen = new LongOpenHashSet();
        LongList frontier = new LongArrayList();
        seen.add(source.asLong());
        frontier.add(source.asLong());
        for (int level = luminance - 1; level > 0 && !frontier.isEmpty(); level--) {
            LongList next = new LongArrayList();
            for (int i = 0; i < frontier.size(); i++) {
                for (Direction side : DIRECTIONS) {
                    long cell = BlockPos.offset(frontier.getLong(i), side);

                    if (!seen.contains(cell) && isClear(cell)) {
                        seen.add(cell);
                        next.add(cell);
                    }
                }
            }
            frontier = next;
        }

        memo.put(source.asLong(), seen);
        return seen;
    }

    /// Light passes a cell with opacity 0 and loses one level. Slabs and stairs count as closed.
    private boolean isClear(long cell) {
        if (clear.containsKey(cell)) {
            return clear.get(cell);
        }

        BlockPos pos = BlockPos.of(cell);
        boolean result = false;

        if (bounds.isInside(pos) && Interior.isLoaded(world, pos)) {
            BlockState state = world.getBlockState(pos);
            result = state.getFluidState().isEmpty()
                    && !state.useShapeForLightOcclusion()
                    && state.getLightDampening() == 0;
        }

        clear.put(cell, result);
        return result;
    }

    private void markLit(LongSet reached) {
        LongIterator iterator = reached.iterator();
        while (iterator.hasNext()) {
            dark.remove(iterator.nextLong());
        }
    }

    private boolean hasDark(Room room) {
        LongIterator iterator = room.own().iterator();
        while (iterator.hasNext()) {
            if (dark.contains(iterator.nextLong())) {
                return true;
            }
        }
        return false;
    }

    private boolean hasFace(BoundingBox box) {
        LongIterator iterator = face.iterator();
        while (iterator.hasNext()) {
            if (box.isInside(BlockPos.of(iterator.nextLong()))) {
                return true;
            }
        }
        return false;
    }

    /// A light inside a second piece box breaks the symmetry of that box.
    private boolean isLanternSpot(Room room, BlockPos lantern) {
        return room.box().isInside(lantern)
                && room.neighbors()
                .stream()
                .noneMatch(other -> other.isInside(lantern))
                && !isInFront(lantern);
    }

    private boolean isInFront(BlockPos light) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            for (int step = 1; step <= FRONT_REACH; step++) {
                BlockPos column = light.relative(side, step);
                for (int dy = -FRONT_BELOW; dy <= 1; dy++) {
                    BlockPos pos = column.above(dy);

                    if (Interior.isLoaded(world, pos) && isKeptClear(pos)) {
                        return true;
                    }
                }

                if (!tools.isPassable(column.asLong())) {
                    break;
                }
            }
        }
        return false;
    }

    private boolean isKeptClear(BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return face.contains(pos.asLong()) || isWindow(state) || state.is(BlockTags.BANNERS);
    }

    private static boolean isOpening(BlockState state) {
        return isWindow(state) || state.is(BlockTags.DOORS);
    }

    private static boolean isWindow(BlockState state) {
        return state.getBlock() instanceof TransparentBlock || state.getBlock() instanceof IronBarsBlock;
    }

    private static TagKey<Block> tag(String path) {
        return TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(NewTenants.MOD_ID, path));
    }

    private record Room(
            BoundingBox box,
            RoomLighting lighting,
            boolean mirrorX,
            List<BoundingBox> neighbors,
            LongList cells,
            LongSet own
    ) {
        BlockPos mirror(BlockPos pos) {
            return mirrorX
                    ? new BlockPos(box.minX() + box.maxX() - pos.getX(), pos.getY(), pos.getZ())
                    : new BlockPos(pos.getX(), pos.getY(), box.minZ() + box.maxZ() - pos.getZ());
        }

        boolean isRoom() {
            return RoomLights.isRoom(box);
        }
    }

    private record Group(List<BlockPos> lanterns, Function<BlockPos, InteriorLights.Placed> placer) {}

    private record Scored<T>(T option, int gain, int order) {}
}
