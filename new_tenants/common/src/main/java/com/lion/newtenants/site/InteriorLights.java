package com.lion.newtenants.site;

import com.lion.newtenants.NewTenants;
import com.lion.newtenants.tenant.Doorways;
import com.lion.newtenants.tenant.Interior;
import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.MushroomBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/// The light engine updates later, so new lanterns count only through the covered cells.
final class InteriorLights {
    static final int MIN_LIGHT = 1;
    static final int LIT_REACH = Blocks.LANTERN.defaultBlockState().getLightEmission() - MIN_LIGHT;
    static final int PLACED_CHAIN = 3;
    static final int NONE = -1;
    static final int POST = 5;
    static final int PIECES_PER_CHECK = 4;
    private static final int SEARCH_DEPTH = LIT_REACH / 2;
    private static final int SCORED_CANDIDATES = 24;
    /// Lanterns keep this distance from mushrooms, so a mushroom gets light 12 or less.
    private static final int MUSHROOM_GAP = 2;
    private static final int BED_CLEARANCE = 4;
    private static final int CORNER = 0;
    private static final int HANGING = 1;
    private static final int WALL = 2;
    private static final int CHAINED = 3;
    private static final int WALL_POST = 4;

    private final ServerLevel world;
    private final BoundingBox bounds;
    private final SiteRecord record;
    private final Block post;
    private final LongSet covered = new LongOpenHashSet();
    private final LongSet bedLanes = new LongOpenHashSet();
    private final LongSet bedZone = new LongOpenHashSet();
    private final Long2BooleanOpenHashMap passable = new Long2BooleanOpenHashMap();
    private final Long2BooleanOpenHashMap enclosed = new Long2BooleanOpenHashMap();
    private int unlit;
    private int lanterns;

    InteriorLights(Site site, SiteRecord record) {
        this.world = site.world();
        this.bounds = site.bounds();
        this.record = record;
        this.post = site.story().lanternPost();
        for (BlockPos head : record.beds) {
            BlockState bed = Interior.isLoaded(world, head) ? world.getBlockState(head) : Blocks.AIR.defaultBlockState();

            if (bed.getBlock() instanceof BedBlock && bed.getValue(BedBlock.PART) == BedPart.HEAD) {
                Direction toFoot = bed.getValue(BedBlock.FACING).getOpposite();
                bedLanes.add(head.relative(toFoot, 2).asLong());
                markBedZone(head);
                markBedZone(head.relative(toFoot));
            }
        }
    }

    private void markBedZone(BlockPos bed) {
        for (int dx = -BED_CLEARANCE; dx <= BED_CLEARANCE; dx++) {
            for (int dz = -BED_CLEARANCE; dz <= BED_CLEARANCE; dz++) {
                bedZone.add(bed.offset(dx, 0, dz).asLong());
            }
        }
    }

    static boolean lightPieces(Site site, SiteRecord record) {
        if (site.story().lightsByRoom()) {
            return RoomLights.lightPieces(site, record);
        }

        long start = System.nanoTime();
        List<StructurePiece> pieces = site.start().getPieces();
        List<BoundingBox> boxes = new ArrayList<>();
        for (int i = 0; i < pieces.size() && boxes.size() < PIECES_PER_CHECK; i++) {
            BoundingBox box = pieces.get(i).getBoundingBox();

            if (record.litPieces.contains(i) || !Interior.isLoaded(site.world(), box.inflatedBy(1))) {
                continue;
            }

            boxes.add(box);
            record.litPieces.add(i);
        }

        if (boxes.isEmpty()) {
            return false;
        }

        InteriorLights lights = new InteriorLights(site, record);
        lights.coverPlacedLights(boxes);
        lights.light(boxes);

        long millis = (System.nanoTime() - start) / 1_000_000L;
        NewTenants.LOGGER.debug(
                "interior lights {}: {} lanterns, {} unlit, {} ms",
                site.structureId(),
                lights.lanterns,
                lights.unlit,
                millis
        );

        return true;
    }

    /// Lanterns set in the same tick are not in the light engine yet.
    private void coverPlacedLights(List<BoundingBox> boxes) {
        for (BlockPos lantern : record.lights) {
            if (Interior.isLoaded(world, lantern)
                    && world.getBlockState(lantern).is(Blocks.LANTERN)
                    && boxes.stream().anyMatch(box -> box.inflatedBy(LIT_REACH).isInside(lantern))) {
                covered.addAll(reach(lantern, LIT_REACH).keySet());
            }
        }
    }

    private void light(List<BoundingBox> boxes) {
        LongSet dark = new LongOpenHashSet();
        List<BlockPos> spots = new ArrayList<>();
        for (BoundingBox box : boxes) {
            for (int y = box.minY(); y <= box.maxY(); y++) {
                for (int x = box.minX(); x <= box.maxX(); x++) {
                    for (int z = box.minZ(); z <= box.maxZ(); z++) {
                        BlockPos pos = new BlockPos(x, y, z);

                        if (isDark(pos)) {
                            dark.add(pos.asLong());
                            spots.add(pos);
                        }
                    }
                }
            }
        }

        for (BlockPos spot : spots) {
            if (covered.contains(spot.asLong())) {
                continue;
            }

            BlockPos placed = placeNear(spot, dark);

            if (placed == null) {
                covered.add(spot.asLong());
                unlit++;
                continue;
            }

            lanterns++;
            covered.addAll(reach(placed, LIT_REACH).keySet());
        }
    }

    private boolean isDark(BlockPos pos) {
        return !covered.contains(pos.asLong())
                && Interior.isWalkable(world, pos)
                && world.getBrightness(LightLayer.BLOCK, pos) < MIN_LIGHT
                && isEnclosed(pos);
    }

    /// The farthest candidates of each kind come first, so the score can reach into the dark area.
    @Nullable
    private BlockPos placeNear(BlockPos spot, LongSet dark) {
        List<Candidate> candidates = new ArrayList<>();
        int order = 0;
        for (Long2IntMap.Entry entry : reach(spot, SEARCH_DEPTH).long2IntEntrySet()) {
            BlockPos cell = BlockPos.of(entry.getLongKey());
            int kind = kind(cell);

            if (kind != NONE && !isNearMushroom(cell)) {
                candidates.add(new Candidate(cell, kind, order++, 0));
            }
        }

        candidates.sort(Comparator.comparingInt(Candidate::kind).thenComparingInt(candidate -> -candidate.order()));
        List<Candidate> ranked = new ArrayList<>();
        for (Candidate candidate : candidates.subList(0, Math.min(SCORED_CANDIDATES, candidates.size()))) {
            ranked.add(candidate.withScore(score(candidate.pos(), dark)));
        }

        ranked.sort(Comparator.comparingInt(Candidate::score).reversed());
        for (Candidate candidate : ranked) {
            if (place(candidate.pos(), candidate.kind()) != null) {
                return candidate.pos();
            }
        }
        return null;
    }

    private int score(BlockPos cell, LongSet dark) {
        int score = 0;
        for (long reached : reach(cell, LIT_REACH).keySet()) {
            if (dark.contains(reached) && !covered.contains(reached)) {
                score++;
            }
        }
        return score;
    }

    private boolean isNearMushroom(BlockPos lantern) {
        for (BlockPos pos : BlockPos.withinManhattan(lantern, MUSHROOM_GAP, MUSHROOM_GAP, MUSHROOM_GAP)) {
            if (pos.distManhattan(lantern) <= MUSHROOM_GAP
                    && Interior.isLoaded(world, pos)
                    && world.getBlockState(pos).getBlock() instanceof MushroomBlock) {
                return true;
            }
        }
        return false;
    }

    int kind(BlockPos cell) {
        if (bedLanes.contains(cell.asLong()) || !world.getBlockState(cell).isAir() || !isEnclosed(cell)) {
            return NONE;
        }

        BlockPos below = cell.below();

        if (isBuiltFace(below, Direction.UP)) {
            return byWalls(cell, CORNER, WALL, NONE);
        }

        if (!isPassable(below.asLong())) {
            return NONE;
        }

        if (!isPassable(below.below().asLong())) {
            return postKind(below);
        }

        if (isBuiltFace(cell.above(), Direction.DOWN)) {
            return HANGING;
        }

        return chainLength(cell) > 0 ? CHAINED : NONE;
    }

    private int postKind(BlockPos floorCell) {
        if (bedZone.contains(floorCell.asLong())
                || !world.getBlockState(floorCell).isAir()
                || !Interior.isWalkable(world, floorCell)
                || !isBuiltFace(floorCell.below(), Direction.UP)
                || Doorways.isNearPassage(world, floorCell)) {
            return NONE;
        }

        return byWalls(floorCell, WALL_POST, WALL_POST, POST);
    }

    boolean canPostAt(BlockPos postCell) {
        BlockPos lantern = postCell.above();
        return world.getBlockState(postCell).isAir()
                && isPassable(postCell.asLong())
                && Interior.isWalkable(world, postCell)
                && !bedZone.contains(postCell.asLong())
                && isBuiltFace(postCell.below(), Direction.UP)
                && byWalls(postCell, WALL_POST, WALL_POST, NONE) != NONE
                && hasRoomWall(postCell)
                && world.getBlockState(lantern).isAir()
                && isPassable(lantern.asLong())
                && isEnclosed(lantern)
                && !Doorways.isNearPassage(world, postCell);
    }

    int hangChain(BlockPos pos) {
        if (bedLanes.contains(pos.asLong())
                || !world.getBlockState(pos).isAir()
                || !isPassable(pos.asLong())
                || !isEnclosed(pos)) {
            return NONE;
        }

        BlockPos below = pos.below();

        if (Interior.isWalkable(world, below) && Doorways.isNearPassage(world, below)) {
            return NONE;
        }

        if (isBuiltFace(pos.above(), Direction.DOWN)) {
            return 0;
        }

        int chain = chainLength(pos);
        return chain > 0 ? chain : NONE;
    }

    private int byWalls(BlockPos cell, int corner, int wall, int open) {
        boolean north = isWall(cell, Direction.NORTH);
        boolean south = isWall(cell, Direction.SOUTH);
        boolean east = isWall(cell, Direction.EAST);
        boolean west = isWall(cell, Direction.WEST);

        if ((north || south) && (east || west)) {
            return corner;
        }

        if (north ^ south ^ east ^ west) {
            return wall;
        }

        return north || south || east || west ? NONE : open;
    }

    private int chainLength(BlockPos cell) {
        BlockPos.MutableBlockPos cursor = cell.mutable();
        for (int length = 1; length <= PLACED_CHAIN; length++) {
            cursor.move(Direction.UP);

            if (!isPassable(cursor.asLong()) || !world.getBlockState(cursor).isAir()) {
                return 0;
            }

            if (isBuiltFace(cursor.above(), Direction.DOWN)) {
                return length;
            }
        }
        return 0;
    }

    private boolean isBuiltFace(BlockPos pos, Direction face) {
        if (!Interior.isLoaded(world, pos)) {
            return false;
        }

        BlockState state = world.getBlockState(pos);

        if (Interior.isNaturalTerrain(state)) {
            return false;
        }

        return face == Direction.UP ? state.isFaceSturdy(world, pos, face)
                : Block.canSupportCenter(world, pos, face);
    }

    /// Furniture is lower than a room wall, which stays solid for three blocks beside the post.
    private boolean hasRoomWall(BlockPos postCell) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (isWall(postCell, side) && isWall(postCell.above(), side) && isWall(postCell.above(2), side)) {
                return true;
            }
        }
        return false;
    }

    private boolean isWall(BlockPos pos, Direction side) {
        BlockPos wall = pos.relative(side);

        if (!Interior.isLoaded(world, wall)) {
            return false;
        }

        return world.getBlockState(wall).isFaceSturdy(world, wall, side.getOpposite());
    }

    @Nullable
    Placed place(BlockPos pos, int kind) {
        if (kind == WALL_POST || kind == POST) {
            return placePost(pos);
        }

        int chain = kind == CHAINED ? chainLength(pos) : 0;

        if (kind == CHAINED && chain == 0) {
            return null;
        }

        return placeLantern(pos, kind == HANGING || kind == CHAINED, chain);
    }

    @Nullable
    Placed placeHanging(BlockPos pos) {
        int chain = hangChain(pos);
        return chain == NONE ? null : placeLantern(pos, true, chain);
    }

    @Nullable
    private Placed placeLantern(BlockPos pos, boolean hangs, int chain) {
        BlockState lantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, hangs);

        if (!world.getBlockState(pos).isAir()) {
            return null;
        }

        for (int i = chain; i >= 1; i--) {
            record.changes.set(world, pos.above(i), Blocks.IRON_CHAIN.defaultBlockState());
        }

        if (!lantern.canSurvive(world, pos)) {
            clear(pos, 1, chain);
            return null;
        }

        record.changes.set(world, pos, lantern);

        if (Doorways.isBedNearPassage(world, record.beds, pos)) {
            clear(pos, 0, chain);
            return null;
        }

        for (int i = 1; i <= chain; i++) {
            passable.put(pos.above(i).asLong(), false);
        }

        record.lights.add(pos.immutable());
        passable.put(pos.asLong(), false);
        return new Placed(pos.immutable(), chain, false);
    }

    @Nullable
    Placed placePost(BlockPos pos) {
        BlockPos floorCell = pos.below();
        BlockState lantern = Blocks.LANTERN.defaultBlockState();

        if (!world.getBlockState(pos).isAir() || !world.getBlockState(floorCell).isAir()) {
            return null;
        }

        record.changes.set(world, floorCell, Block.updateFromNeighbourShapes(post.defaultBlockState(), world, floorCell));

        if (!lantern.canSurvive(world, pos)) {
            clear(floorCell, 0, 0);
            return null;
        }

        record.changes.set(world, pos, lantern);

        if (Doorways.isBedNearPassage(world, record.beds, floorCell)) {
            clear(floorCell, 0, 1);
            return null;
        }

        record.lights.add(pos.immutable());
        passable.put(floorCell.asLong(), false);
        passable.put(pos.asLong(), false);
        return new Placed(pos.immutable(), 0, true);
    }

    void undo(Placed placed) {
        BlockPos lantern = placed.lantern();
        record.lights.remove(lantern);
        clear(lantern, 0, placed.chain());
        for (int i = 0; i <= placed.chain(); i++) {
            passable.remove(lantern.above(i).asLong());
        }

        if (placed.post()) {
            clear(lantern.below(), 0, 0);
            passable.remove(lantern.below().asLong());
        }
    }

    /// Sets the cells back to air and leaves the journal as is. The journal keeps the first recorded state.
    private void clear(BlockPos base, int from, int to) {
        for (int i = from; i <= to; i++) {
            world.setBlock(base.above(i), Blocks.AIR.defaultBlockState(), BlockJournal.SILENT);
        }
    }

    Long2IntLinkedOpenHashMap reach(BlockPos start, int maxDepth) {
        Long2IntLinkedOpenHashMap seen = new Long2IntLinkedOpenHashMap();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        seen.put(start.asLong(), 0);
        queue.enqueue(start.asLong());
        while (!queue.isEmpty()) {
            long cell = queue.dequeueLong();
            int depth = seen.get(cell);

            if (depth >= maxDepth) {
                continue;
            }

            for (Direction side : Direction.values()) {
                long next = BlockPos.offset(cell, side);

                if (!seen.containsKey(next) && isPassable(next)) {
                    seen.put(next, depth + 1);
                    queue.enqueue(next);
                }
            }
        }
        return seen;
    }

    boolean isPassable(long cell) {
        if (passable.containsKey(cell)) {
            return passable.get(cell);
        }

        BlockPos pos = BlockPos.of(cell);
        boolean result = bounds.isInside(pos) && Interior.isLoaded(world, pos) && Interior.isPassable(world, pos);
        passable.put(cell, result);
        return result;
    }

    boolean isEnclosed(BlockPos pos) {
        long cell = pos.asLong();

        if (enclosed.containsKey(cell)) {
            return enclosed.get(cell);
        }

        boolean result = Interior.isEnclosed(world, bounds, pos);
        enclosed.put(cell, result);
        return result;
    }

    record Placed(BlockPos lantern, int chain, boolean post) {}

    private record Candidate(BlockPos pos, int kind, int order, int score) {
        Candidate withScore(int newScore) {
            return new Candidate(pos, kind, order, newScore);
        }
    }
}
