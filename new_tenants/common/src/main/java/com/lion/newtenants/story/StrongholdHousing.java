package com.lion.newtenants.story;

import com.lion.newtenants.site.Site;
import com.lion.newtenants.site.SiteRecord;
import com.lion.newtenants.tenant.Interior;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/// Coordinates are local to a piece, as in the vanilla stronghold generator.
final class StrongholdHousing {
    static final Block FENCE = Blocks.SPRUCE_FENCE;
    private static final Block DOOR = Blocks.SPRUCE_DOOR;
    private static final long PIECE_SALT = 0x6A09E667F3BCC909L;
    private static final long PALETTE_SALT = 0xBB67AE8584CAA73BL;
    private static final int CARPET_RING = 2;
    private static final int MAX_POTS = 2;
    private static final int FLOOR = 1;
    private static final int MAX_CANDLES = 3;
    private static final int PORTAL_WATER_X = 5;
    private static final int PORTAL_WATER_Z = 10;
    private static final int CENTER = 5;
    private static final int INNER = 2;
    private static final int MIDDLE = 3;
    private static final int OUTER = 4;
    private static final int QUADRANTS = 4;
    private static final int FOUNTAIN_TOP = 4;
    private static final int FOUNTAIN_LAMP = 5;
    private static final int GALLERY_EDGE = 2;
    private static final int GALLERY_FLOOR = 3;
    private static final int MIN_PALETTE = 3;
    private static final int MAX_PALETTE = 4;
    private static final Set<StructurePieceType> QUIET = Set.of(
            StructurePieceType.STRONGHOLD_LIBRARY,
            StructurePieceType.STRONGHOLD_PORTAL_ROOM
    );
    private static final Set<StructurePieceType> NO_BEDS = QUIET;
    private static final Set<StructurePieceType> ROOMS = Set.of(
            StructurePieceType.STRONGHOLD_ROOM_CROSSING,
            StructurePieceType.STRONGHOLD_FIVE_CROSSING
    );
    private static final Set<StructurePieceType> JOB_ROOMS = Set.of(
            StructurePieceType.STRONGHOLD_ROOM_CROSSING,
            StructurePieceType.STRONGHOLD_FIVE_CROSSING,
            StructurePieceType.STRONGHOLD_LIBRARY
    );
    private static final List<Block> CROPS = List.of(Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS);
    private static final List<Block> FLOWERS = List.of(
            Blocks.DANDELION,
            Blocks.POPPY,
            Blocks.AZURE_BLUET,
            Blocks.OXEYE_DAISY,
            Blocks.CORNFLOWER,
            Blocks.ORANGE_TULIP,
            Blocks.RED_TULIP,
            Blocks.PINK_TULIP,
            Blocks.WHITE_TULIP
    );
    private static final List<Block> BUSHES = List.of(Blocks.AZALEA, Blocks.FLOWERING_AZALEA);
    private static final List<Shade> SHADES = List.of(
            new Shade(Blocks.CARPET.red(), Blocks.BED.red()),
            new Shade(Blocks.CARPET.brown(), Blocks.BED.brown()),
            new Shade(Blocks.CARPET.lightGray(), Blocks.BED.lightGray()),
            new Shade(Blocks.CARPET.cyan(), Blocks.BED.cyan()),
            new Shade(Blocks.CARPET.green(), Blocks.BED.green()),
            new Shade(Blocks.CARPET.white(), Blocks.BED.white())
    );
    private static final List<List<Quadrant>> MIRRORED_PAIRS = List.of(
            List.of(new Quadrant(-1, -1), new Quadrant(1, 1)),
            List.of(new Quadrant(1, -1), new Quadrant(-1, 1))
    );

    private StrongholdHousing() {}

    static List<Integer> pending(Site site, SiteRecord record) {
        List<StructurePiece> pieces = site.start().getPieces();
        List<Integer> pending = new ArrayList<>();
        for (int i = 0; i < pieces.size(); i++) {
            if (!record.furnishedPieces.contains(i)
                    && Interior.isLoaded(site.world(), pieces.get(i).getBoundingBox().inflatedBy(1))) {
                pending.add(i);
            }
        }
        return pending;
    }

    static void strip(Site site, SiteRecord record, List<Integer> pieces) {
        for (int index : pieces) {
            StructurePiece piece = site.start().getPieces().get(index);
            BoundingBox box = piece.getBoundingBox();
            Inhabited.clearRemoved(site, record, box);
            Inhabited.replaceDoors(site, record, box, DOOR);
            Inhabited.replaceBars(site, record, box, FENCE);

            if (piece.getType() == StructurePieceType.STRONGHOLD_PORTAL_ROOM) {
                BlockState cauldron = Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3);
                Inhabited.replace(site, record, box, Inhabited.SPAWNERS, cauldron);
            }
        }
    }

    static void furnishBeds(Site site, SiteRecord record) {
        ServerLevel world = site.world();
        List<Shade> palette = palette(site);
        Dormitory.furnish(
                site,
                record,
                (index, number) -> bedShade(palette, index, number).bed(),
                StructurePieceType.STRONGHOLD_ROOM_CROSSING,
                piece -> NO_BEDS.contains(piece.getType()) || isFountain(world, piece),
                true
        );
    }

    static void decorate(Site site, SiteRecord record, List<Integer> pieces) {
        List<StructurePiece> children = site.start().getPieces();
        int bell = StructurePieces.largestIndex(site.start(), index -> !QUIET.contains(children.get(index).getType()));
        List<Shade> palette = palette(site);
        for (int index : pieces) {
            StructurePiece piece = children.get(index);
            RandomSource random = site.random(PIECE_SALT ^ index);

            if (index == bell) {
                Inhabited.placeBell(site, record, piece.getBoundingBox());
            }

            if (piece.getType() == StructurePieceType.STRONGHOLD_PORTAL_ROOM) {
                portalGarden(site, record, piece, random);
            } else if (piece.getType() == StructurePieceType.STRONGHOLD_PRISON_HALL) {
                prisonCells(site, record, piece, random);
            } else if (piece.getType() == StructurePieceType.STRONGHOLD_LIBRARY) {
                libraryCandles(site, record, piece, random);
            } else if (ROOMS.contains(piece.getType())) {
                furnishRoom(site, record, piece, index, bedShade(palette, index, 0), random);
            }

            record.furnishedPieces.add(index);
        }
    }

    static List<BoundingBox> jobRooms(Site site, SiteRecord record) {
        return jobRooms(site, record, false);
    }

    static List<BoundingBox> spareJobRooms(Site site, SiteRecord record) {
        return jobRooms(site, record, true);
    }

    private static List<BoundingBox> jobRooms(Site site, SiteRecord record, boolean planted) {
        return site.start().getPieces()
                .stream()
                .filter(piece -> JOB_ROOMS.contains(piece.getType()))
                .filter(piece -> (theme(site.world(), record, piece) != Theme.LIVING) == planted)
                .map(StructurePiece::getBoundingBox)
                .toList();
    }

    private static Theme theme(ServerLevel world, SiteRecord record, StructurePiece piece) {
        if (piece.getType() != StructurePieceType.STRONGHOLD_ROOM_CROSSING
                || !Interior.isLoaded(world, piece.getBoundingBox())) {
            return Theme.LIVING;
        }

        if (isFountain(world, piece)) {
            return Theme.GARDEN;
        }

        boolean living = Inhabited.hasBed(record, piece.getBoundingBox()) || isGallery(world, piece);
        return living ? Theme.LIVING : Theme.PLANTS;
    }

    private static boolean isFountain(ServerLevel world, StructurePiece piece) {
        BlockPos top = StructurePieces.local(piece, CENTER, FOUNTAIN_TOP, CENTER);
        return piece.getType() == StructurePieceType.STRONGHOLD_ROOM_CROSSING
                && Interior.isLoaded(world, top)
                && world.getBlockState(top).is(Blocks.WATER)
                && world.getBlockState(top.below()).is(Blocks.STONE_BRICKS);
    }

    private static boolean isGallery(ServerLevel world, StructurePiece piece) {
        BlockPos plank = StructurePieces.local(piece, GALLERY_EDGE, GALLERY_FLOOR, CENTER);
        return Interior.isLoaded(world, plank) && world.getBlockState(plank).is(Blocks.OAK_PLANKS);
    }

    private static List<Shade> palette(Site site) {
        RandomSource random = site.random(PALETTE_SALT);
        List<Shade> shades = Util.toShuffledList(SHADES.stream(), random);
        return shades.subList(0, MIN_PALETTE + random.nextInt(MAX_PALETTE - MIN_PALETTE + 1));
    }

    private static Shade bedShade(List<Shade> palette, int index, int number) {
        return palette.get((index + number % 2) % palette.size());
    }

    private static void portalGarden(Site site, SiteRecord record, StructurePiece piece, RandomSource random) {
        cropBed(site, record, piece, 1, 1, 1, 3, random);
        cropBed(site, record, piece, 9, 1, 9, 3, random);
        cropBed(site, record, piece, 4, 9, 6, 11, random);
        RoomDecor.lanternPost(site, record, StructurePieces.local(piece, 3, 2, 8), FENCE);
        RoomDecor.lanternPost(site, record, StructurePieces.local(piece, 7, 2, 12), FENCE);
    }

    private static void cropBed(
            Site site,
            SiteRecord record,
            StructurePiece piece,
            int x1,
            int z1,
            int x2,
            int z2,
            RandomSource random
    ) {
        ServerLevel world = site.world();
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                BlockPos pos = StructurePieces.local(piece, x, FLOOR, z);

                if (!world.getBlockState(pos).is(Inhabited.LAVA) || !world.getBlockState(pos.above()).isAir()) {
                    continue;
                }

                if (x == PORTAL_WATER_X && z == PORTAL_WATER_Z) {
                    record.changes.set(world, pos, Blocks.WATER.defaultBlockState());
                    continue;
                }

                record.changes.set(world, pos, Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7));
                CropBlock crop = (CropBlock) CROPS.get(random.nextInt(CROPS.size()));
                record.changes.set(world, pos.above(), crop.getStateForAge(random.nextInt(crop.getMaxAge() + 1)));
            }
        }
    }

    private static void prisonCells(Site site, SiteRecord record, StructurePiece piece, RandomSource random) {
        boolean firstIsStore = random.nextBoolean();
        prisonCell(site, record, piece, false, firstIsStore, random);
        prisonCell(site, record, piece, true, !firstIsStore, random);
    }

    private static void prisonCell(
            Site site,
            SiteRecord record,
            StructurePiece piece,
            boolean second,
            boolean store,
            RandomSource random
    ) {
        ServerLevel world = site.world();
        BlockPos corner = StructurePieces.local(piece, 7, FLOOR, second ? 9 : 1);
        BlockPos side = StructurePieces.local(piece, 6, FLOOR, second ? 9 : 1);
        BlockPos front = StructurePieces.local(piece, 7, FLOOR, second ? 6 : 4);
        BlockState barrel = Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP);

        if (store) {
            Inhabited.placeContainer(site, record, corner, barrel, Inhabited.PANTRY);
            Inhabited.placeContainer(site, record, side, barrel, Inhabited.PANTRY);
            Inhabited.placeContainer(site, record, front, Inhabited.chestAgainstWall(world, front), Inhabited.PANTRY);
            return;
        }

        Inhabited.placeContainer(site, record, corner, Inhabited.chestAgainstWall(world, corner), Inhabited.PANTRY);
        RoomDecor.placePot(site, record, front, random);
    }

    private static void libraryCandles(Site site, SiteRecord record, StructurePiece piece, RandomSource random) {
        ServerLevel world = site.world();
        for (int z = 3; z < 12; z += 2) {
            for (int x = 3; x <= 9; x += 3) {
                if (!random.nextBoolean()) {
                    continue;
                }

                BlockPos pos = StructurePieces.local(piece, x + random.nextInt(2), 4, z);
                BlockPos below = pos.below();

                if (world.getBlockState(pos).isAir()
                        && world.getBlockState(below).isFaceSturdy(world, below, Direction.UP)) {
                    BlockState candle = Blocks.CANDLE.defaultBlockState()
                            .setValue(CandleBlock.CANDLES, 1 + random.nextInt(MAX_CANDLES))
                            .setValue(CandleBlock.LIT, true);
                    record.changes.set(world, pos, candle);
                }
            }
        }
    }

    private static void furnishRoom(
            Site site,
            SiteRecord record,
            StructurePiece piece,
            int index,
            Shade shade,
            RandomSource random
    ) {
        BoundingBox box = piece.getBoundingBox();
        Theme theme = theme(site.world(), record, piece);
        int fields = switch (theme) {
            case GARDEN -> mushroomGarden(site, record, piece);
            case PLANTS -> plantBeds(site, record, piece, random);
            case LIVING -> 0;
        };

        if (fields == QUADRANTS) {
            record.litPieces.add(index);
        }

        if (theme == Theme.LIVING || (theme == Theme.PLANTS && fields == 0)) {
            RoomDecor.carpet(site, record, box, CARPET_RING, shade.carpet());
            RoomDecor.placePots(site, record, box, MAX_POTS, random);
        }

        RoomDecor.hangPainting(site, box, random);
    }

    /// Mushrooms stay on mycelium and podzol at any light.
    private static int mushroomGarden(Site site, SiteRecord record, StructurePiece piece) {
        LongSet beds = Inhabited.bedCells(site.world(), record);
        boolean allOpen = MIRRORED_PAIRS.stream()
                .flatMap(List::stream)
                .allMatch(quadrant -> isOpenField(site, beds, piece, quadrant, false));

        if (!allOpen) {
            return 0;
        }

        for (int pair = 0; pair < MIRRORED_PAIRS.size(); pair++) {
            List<Quadrant> quadrants = MIRRORED_PAIRS.get(pair);
            Block soil = pair == 0 ? Blocks.MYCELIUM : Blocks.PODZOL;
            Block mushroom = pair == 0 ? Blocks.RED_MUSHROOM : Blocks.BROWN_MUSHROOM;
            for (Quadrant quadrant : quadrants) {
                mushroomField(site, record, piece, quadrant, soil, mushroom);
            }
        }

        boolean lit = RoomDecor.hangLantern(site, record, StructurePieces.local(piece, CENTER, FOUNTAIN_LAMP, CENTER));
        return lit ? QUADRANTS : 0;
    }

    private static void mushroomField(
            Site site,
            SiteRecord record,
            StructurePiece piece,
            Quadrant quadrant,
            Block soil,
            Block mushroom
    ) {
        ServerLevel world = site.world();
        for (BlockPos cell : quadrant.cells(piece, false)) {
            record.changes.set(world, cell.below(), soil.defaultBlockState());

            if (world.getBlockState(cell).isAir()) {
                record.changes.set(world, cell, mushroom.defaultBlockState());
            }
        }
    }

    private static int plantBeds(Site site, SiteRecord record, StructurePiece piece, RandomSource random) {
        ServerLevel world = site.world();
        LongSet beds = Inhabited.bedCells(world, record);
        boolean cropsFirst = random.nextBoolean();
        CropBlock crop = (CropBlock) CROPS.get(random.nextInt(CROPS.size()));
        Block bush = BUSHES.get(random.nextInt(BUSHES.size()));
        Block flower = FLOWERS.get(random.nextInt(FLOWERS.size()));
        Block border = FLOWERS.get(random.nextInt(FLOWERS.size()));
        boolean allOpen = true;
        for (int pair = 0; pair < MIRRORED_PAIRS.size(); pair++) {
            boolean crops = (pair == 0) == cropsFirst;
            allOpen &= MIRRORED_PAIRS.get(pair)
                    .stream()
                    .allMatch(quadrant -> isOpenField(site, beds, piece, quadrant, true)
                            && (!crops || holdsWater(world, quadrant.cell(piece, MIDDLE, MIDDLE).below())));
        }

        if (!allOpen) {
            return 0;
        }

        int fields = 0;
        for (int pair = 0; pair < MIRRORED_PAIRS.size(); pair++) {
            boolean crops = (pair == 0) == cropsFirst;
            for (Quadrant quadrant : MIRRORED_PAIRS.get(pair)) {
                boolean done = crops ? cropField(site, record, piece, quadrant, crop, random)
                        : flowerField(site, record, piece, quadrant, List.of(bush, flower, border));

                if (done) {
                    fields++;
                }
            }
        }
        return fields;
    }

    /// The post lantern gives every crop block light 10 or more.
    private static boolean cropField(
            Site site,
            SiteRecord record,
            StructurePiece piece,
            Quadrant quadrant,
            CropBlock crop,
            RandomSource random
    ) {
        ServerLevel world = site.world();

        if (!RoomDecor.lanternPost(site, record, quadrant.cell(piece, INNER, INNER), FENCE)) {
            return false;
        }

        BlockPos water = quadrant.cell(piece, MIDDLE, MIDDLE);
        for (BlockPos cell : quadrant.cells(piece, false)) {
            if (cell.equals(water)) {
                record.changes.set(world, cell.below(), Blocks.WATER.defaultBlockState());
                continue;
            }

            record.changes.set(world, cell.below(), Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7));
            record.changes.set(world, cell, crop.getStateForAge(random.nextInt(crop.getMaxAge() + 1)));
        }
        return true;
    }

    private static boolean flowerField(
            Site site,
            SiteRecord record,
            StructurePiece piece,
            Quadrant quadrant,
            List<Block> plants
    ) {
        ServerLevel world = site.world();
        BlockPos corner = quadrant.cell(piece, OUTER, OUTER);
        for (BlockPos cell : quadrant.cells(piece, true)) {
            Block soil = cell.equals(corner) ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK;
            record.changes.set(world, cell.below(), soil.defaultBlockState());
        }

        boolean lit = RoomDecor.lanternPost(site, record, quadrant.cell(piece, INNER, INNER), FENCE);
        Inhabited.setNearBeds(world, record, corner, plants.get(0).defaultBlockState());
        for (int a = INNER; a <= OUTER; a++) {
            for (int b = INNER; b <= OUTER; b++) {
                BlockPos cell = quadrant.cell(piece, a, b);

                if (world.getBlockState(cell).isAir()) {
                    record.changes.set(world, cell, plants.get(1 + (a + b) % 2).defaultBlockState());
                }
            }
        }
        return lit;
    }

    /// Only posts and bushes are solid, so only they must stay clear of passages.
    private static boolean isOpenField(
            Site site,
            LongSet beds,
            StructurePiece piece,
            Quadrant quadrant,
            boolean withInner
    ) {
        ServerLevel world = site.world();
        List<BlockPos> solids = List.of(quadrant.cell(piece, INNER, INNER), quadrant.cell(piece, OUTER, OUTER));
        return quadrant.cells(piece, withInner)
                .stream()
                .allMatch(cell -> Interior.isLoaded(world, cell)
                        && !beds.contains(cell.asLong())
                        && Inhabited.isFreeFloor(world, cell)
                        && world.getBlockState(cell.below()).is(Inhabited.SOIL_FLOOR)
                        && (!solids.contains(cell) || Inhabited.isFreeSpot(site, beds, cell)));
    }

    private static boolean holdsWater(ServerLevel world, BlockPos water) {
        BlockPos below = water.below();
        return Interior.isLoaded(world, below)
                && world.getBlockState(below).isFaceSturdy(world, below, Direction.UP);
    }

    private enum Theme {
        LIVING,
        GARDEN,
        PLANTS
    }

    private record Shade(Block carpet, Block bed) {}

    private record Quadrant(int signX, int signZ) {
        BlockPos cell(StructurePiece piece, int offsetX, int offsetZ) {
            return StructurePieces.local(piece, CENTER + signX * offsetX, FLOOR, CENTER + signZ * offsetZ);
        }

        List<BlockPos> cells(StructurePiece piece, boolean withInner) {
            List<BlockPos> cells = new ArrayList<>();
            for (int a = INNER; a <= OUTER; a++) {
                for (int b = INNER; b <= OUTER; b++) {
                    if (withInner || a != INNER || b != INNER) {
                        cells.add(cell(piece, a, b));
                    }
                }
            }
            return cells;
        }
    }
}
