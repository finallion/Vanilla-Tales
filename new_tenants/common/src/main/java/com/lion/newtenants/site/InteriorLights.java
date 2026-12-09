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
import net.minecraft.block.BedBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LanternBlock;
import net.minecraft.block.MushroomPlantBlock;
import net.minecraft.block.enums.BedPart;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructurePiece;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.LightType;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/// The light engine updates later, so new lanterns count only through the covered cells.
final class InteriorLights {
    static final int MIN_LIGHT = 1;
    static final int LIT_REACH = Blocks.LANTERN.getDefaultState().getLuminance() - MIN_LIGHT;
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

    private final ServerWorld world;
    private final BlockBox bounds;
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
            BlockState bed = Interior.isLoaded(world, head) ? world.getBlockState(head) : Blocks.AIR.getDefaultState();

            if (bed.getBlock() instanceof BedBlock && bed.get(BedBlock.PART) == BedPart.HEAD) {
                Direction toFoot = bed.get(BedBlock.FACING).getOpposite();
                bedLanes.add(head.offset(toFoot, 2).asLong());
                markBedZone(head);
                markBedZone(head.offset(toFoot));
            }
        }
    }

    private void markBedZone(BlockPos bed) {
        for (int dx = -BED_CLEARANCE; dx <= BED_CLEARANCE; dx++) {
            for (int dz = -BED_CLEARANCE; dz <= BED_CLEARANCE; dz++) {
                bedZone.add(bed.add(dx, 0, dz).asLong());
            }
        }
    }

    static boolean lightPieces(Site site, SiteRecord record) {
        if (site.story().lightsByRoom()) {
            return RoomLights.lightPieces(site, record);
        }

        long start = System.nanoTime();
        List<StructurePiece> pieces = site.start().getChildren();
        List<BlockBox> boxes = new ArrayList<>();
        for (int i = 0; i < pieces.size() && boxes.size() < PIECES_PER_CHECK; i++) {
            BlockBox box = pieces.get(i).getBoundingBox();

            if (record.litPieces.contains(i) || !Interior.isLoaded(site.world(), box.expand(1))) {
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
    private void coverPlacedLights(List<BlockBox> boxes) {
        for (BlockPos lantern : record.lights) {
            if (Interior.isLoaded(world, lantern)
                    && world.getBlockState(lantern).isOf(Blocks.LANTERN)
                    && boxes.stream().anyMatch(box -> box.expand(LIT_REACH).contains(lantern))) {
                covered.addAll(reach(lantern, LIT_REACH).keySet());
            }
        }
    }

    private void light(List<BlockBox> boxes) {
        LongSet dark = new LongOpenHashSet();
        List<BlockPos> spots = new ArrayList<>();
        for (BlockBox box : boxes) {
            for (int y = box.getMinY(); y <= box.getMaxY(); y++) {
                for (int x = box.getMinX(); x <= box.getMaxX(); x++) {
                    for (int z = box.getMinZ(); z <= box.getMaxZ(); z++) {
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
                && world.getLightLevel(LightType.BLOCK, pos) < MIN_LIGHT
                && isEnclosed(pos);
    }

    /// The farthest candidates of each kind come first, so the score can reach into the dark area.
    @Nullable
    private BlockPos placeNear(BlockPos spot, LongSet dark) {
        List<Candidate> candidates = new ArrayList<>();
        int order = 0;
        for (Long2IntMap.Entry entry : reach(spot, SEARCH_DEPTH).long2IntEntrySet()) {
            BlockPos cell = BlockPos.fromLong(entry.getLongKey());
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
        for (BlockPos pos : BlockPos.iterateOutwards(lantern, MUSHROOM_GAP, MUSHROOM_GAP, MUSHROOM_GAP)) {
            if (pos.getManhattanDistance(lantern) <= MUSHROOM_GAP
                    && Interior.isLoaded(world, pos)
                    && world.getBlockState(pos).getBlock() instanceof MushroomPlantBlock) {
                return true;
            }
        }
        return false;
    }

    int kind(BlockPos cell) {
        if (bedLanes.contains(cell.asLong()) || !world.getBlockState(cell).isAir() || !isEnclosed(cell)) {
            return NONE;
        }

        BlockPos below = cell.down();

        if (isBuiltFace(below, Direction.UP)) {
            return byWalls(cell, CORNER, WALL, NONE);
        }

        if (!isPassable(below.asLong())) {
            return NONE;
        }

        if (!isPassable(below.down().asLong())) {
            return postKind(below);
        }

        if (isBuiltFace(cell.up(), Direction.DOWN)) {
            return HANGING;
        }

        return chainLength(cell) > 0 ? CHAINED : NONE;
    }

    private int postKind(BlockPos floorCell) {
        if (bedZone.contains(floorCell.asLong())
                || !world.getBlockState(floorCell).isAir()
                || !Interior.isWalkable(world, floorCell)
                || !isBuiltFace(floorCell.down(), Direction.UP)
                || Doorways.isNearPassage(world, floorCell)) {
            return NONE;
        }

        return byWalls(floorCell, WALL_POST, WALL_POST, POST);
    }

    boolean canPostAt(BlockPos postCell) {
        BlockPos lantern = postCell.up();
        return world.getBlockState(postCell).isAir()
                && isPassable(postCell.asLong())
                && Interior.isWalkable(world, postCell)
                && !bedZone.contains(postCell.asLong())
                && isBuiltFace(postCell.down(), Direction.UP)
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

        BlockPos below = pos.down();

        if (Interior.isWalkable(world, below) && Doorways.isNearPassage(world, below)) {
            return NONE;
        }

        if (isBuiltFace(pos.up(), Direction.DOWN)) {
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
        BlockPos.Mutable cursor = cell.mutableCopy();
        for (int length = 1; length <= PLACED_CHAIN; length++) {
            cursor.move(Direction.UP);

            if (!isPassable(cursor.asLong()) || !world.getBlockState(cursor).isAir()) {
                return 0;
            }

            if (isBuiltFace(cursor.up(), Direction.DOWN)) {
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

        return face == Direction.UP ? state.isSideSolidFullSquare(world, pos, face)
                : Block.sideCoversSmallSquare(world, pos, face);
    }

    /// Furniture is lower than a room wall, which stays solid for three blocks beside the post.
    private boolean hasRoomWall(BlockPos postCell) {
        for (Direction side : Direction.Type.HORIZONTAL) {
            if (isWall(postCell, side) && isWall(postCell.up(), side) && isWall(postCell.up(2), side)) {
                return true;
            }
        }
        return false;
    }

    private boolean isWall(BlockPos pos, Direction side) {
        BlockPos wall = pos.offset(side);

        if (!Interior.isLoaded(world, wall)) {
            return false;
        }

        return world.getBlockState(wall).isSideSolidFullSquare(world, wall, side.getOpposite());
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
        BlockState lantern = Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING, hangs);

        if (!world.getBlockState(pos).isAir()) {
            return null;
        }

        for (int i = chain; i >= 1; i--) {
            record.changes.set(world, pos.up(i), Blocks.IRON_CHAIN.getDefaultState());
        }

        if (!lantern.canPlaceAt(world, pos)) {
            clear(pos, 1, chain);
            return null;
        }

        record.changes.set(world, pos, lantern);

        if (Doorways.isBedNearPassage(world, record.beds, pos)) {
            clear(pos, 0, chain);
            return null;
        }

        for (int i = 1; i <= chain; i++) {
            passable.put(pos.up(i).asLong(), false);
        }

        record.lights.add(pos.toImmutable());
        passable.put(pos.asLong(), false);
        return new Placed(pos.toImmutable(), chain, false);
    }

    @Nullable
    Placed placePost(BlockPos pos) {
        BlockPos floorCell = pos.down();
        BlockState lantern = Blocks.LANTERN.getDefaultState();

        if (!world.getBlockState(pos).isAir() || !world.getBlockState(floorCell).isAir()) {
            return null;
        }

        record.changes.set(world, floorCell, Block.postProcessState(post.getDefaultState(), world, floorCell));

        if (!lantern.canPlaceAt(world, pos)) {
            clear(floorCell, 0, 0);
            return null;
        }

        record.changes.set(world, pos, lantern);

        if (Doorways.isBedNearPassage(world, record.beds, floorCell)) {
            clear(floorCell, 0, 1);
            return null;
        }

        record.lights.add(pos.toImmutable());
        passable.put(floorCell.asLong(), false);
        passable.put(pos.asLong(), false);
        return new Placed(pos.toImmutable(), 0, true);
    }

    void undo(Placed placed) {
        BlockPos lantern = placed.lantern();
        record.lights.remove(lantern);
        clear(lantern, 0, placed.chain());
        for (int i = 0; i <= placed.chain(); i++) {
            passable.remove(lantern.up(i).asLong());
        }

        if (placed.post()) {
            clear(lantern.down(), 0, 0);
            passable.remove(lantern.down().asLong());
        }
    }

    /// Sets the cells back to air and leaves the journal as is. The journal keeps the first recorded state.
    private void clear(BlockPos base, int from, int to) {
        for (int i = from; i <= to; i++) {
            world.setBlockState(base.up(i), Blocks.AIR.getDefaultState(), BlockJournal.SILENT);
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

        BlockPos pos = BlockPos.fromLong(cell);
        boolean result = bounds.contains(pos) && Interior.isLoaded(world, pos) && Interior.isPassable(world, pos);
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
