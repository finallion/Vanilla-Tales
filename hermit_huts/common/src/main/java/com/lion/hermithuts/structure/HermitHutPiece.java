package com.lion.hermithuts.structure;

import com.lion.hermithuts.HermitHuts;
import com.lion.hermithuts.config.HermitHutsConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.npc.villager.VillagerType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.MushroomBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BambooLeaves;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.configurations.SimpleBlockConfiguration;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.ScatteredFeaturePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class HermitHutPiece extends ScatteredFeaturePiece {
    public static final String HERMIT_TAG = "hermit_huts_hermit";
    public static final String PENDING_TAG = "hermit_huts_pending";
    private static final int DOOR_X = 5;
    private static final String SPAWNED_KEY = "HermitSpawned";
    private static final int WIDTH = 11;
    private static final int DEPTH = 15;
    private static final int HEIGHT = 10;
    private static final int SINK = -2;
    private static final int CENTER_X = DOOR_X;
    private static final int CENTER_Z = 9;
    private static final int RIM = 4;
    private static final int WALL = 3;
    private static final int ROOM = 2;
    private static final int DOOR_Z = CENTER_Z - WALL;
    private static final int PORCH_Z = DOOR_Z - 2;
    private static final int YARD_DEPTH = DOOR_Z - 1;
    private static final int BACK_Z = CENTER_Z + WALL;
    private static final int FLUE_Z = CENTER_Z + RIM;
    private static final int CEILING_Y = 4;
    private static final int HEARTH_TOP_Y = 3;
    private static final int STACK_Y = HEARTH_TOP_Y + 3;
    private static final int GROUND_Y = 1;
    private static final int YARD_SCAN_BELOW = 4;
    private static final int WALK_Y = 2;
    private static final int TOP_Y = HEIGHT - 1;
    private static final int NO_MOUND = -1;
    private static final int LEAVES_CHANCE = 15;
    private static final int PLANT_CHANCE = 25;
    private static final int FLOWER_CHANCE = 10;
    private static final int VINE_CHANCE = 35;
    private static final ResourceKey<LootTable> BARREL_LOOT = ResourceKey.create(
            Registries.LOOT_TABLE,
            Identifier.fromNamespaceAndPath(HermitHuts.MOD_ID, "chests/hermit_barrel")
    );
    private static final long X_MIX = 341873128712L;
    private static final long Z_MIX = 132897987541L;
    private static final long COLUMN_MIX = 0x9E3779B97F4A7C15L;
    private static final long GROWTH_MIX = 0x2545F4914F6CDD1DL;
    private static final long VINE_MIX = 0x5DEECE66DL;

    private enum Bulge {
        LEFT,
        RIGHT,
        BACK
    }

    private record Slot(int x, int z, Direction into) {}

    private record Yard(Block[][] tops, Block[][] subsoils, BlockState[][] snow) {}

    private boolean hermitSpawned;

    public HermitHutPiece(int startX, int startZ, Direction facing) {
        super(HermitHutStructures.PIECE_TYPE, startX, 64, startZ, WIDTH, HEIGHT, DEPTH, facing);
    }

    public HermitHutPiece(CompoundTag nbt) {
        super(HermitHutStructures.PIECE_TYPE, nbt);
        this.hermitSpawned = nbt.getBooleanOr(SPAWNED_KEY, false);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag nbt) {
        super.addAdditionalSaveData(context, nbt);
        nbt.putBoolean(SPAWNED_KEY, this.hermitSpawned);
    }

    private BlockPos column(int x, int z) {
        return this.getWorldPos(x, 0, z).immutable();
    }

    /// Returns the box corners at ground level. The two front corners come first.
    public List<BlockPos> corners() {
        return List.of(
                this.column(0, 0),
                this.column(WIDTH - 1, 0),
                this.column(0, DEPTH - 1),
                this.column(WIDTH - 1, DEPTH - 1)
        );
    }

    @Override
    public void postProcess(
            WorldGenLevel world,
            StructureManager structureAccessor,
            ChunkGenerator chunkGenerator,
            RandomSource random,
            BoundingBox chunkBox,
            ChunkPos chunkPos,
            BlockPos pivot
    ) {
        if (!this.updateAverageGroundHeight(world, chunkBox, SINK)) {
            return;
        }

        BlockPos center = this.getWorldPos(CENTER_X, 1, CENTER_Z);
        HutStyle style = HutStyle.at(world.getBiome(center), center, world.getSeaLevel());
        Yard yard = this.sampleYard(world, chunkBox, style);
        HermitProfile profile = HermitProfile.at(this.boundingBox.minX(), this.boundingBox.minZ());
        long seed = this.layoutSeed(world.getSeed());
        RandomSource layout = RandomSource.create(seed);
        Bulge bulge = Bulge.values()[layout.nextInt(Bulge.values().length)];

        int[][] tops = new int[WIDTH][DEPTH];
        for (int x = 0; x < WIDTH; x++) {
            for (int z = 0; z < DEPTH; z++) {
                tops[x][z] = this.buildColumn(world, chunkBox, style, bulge, seed, x, z);
            }
        }
        this.buildYard(world, chunkBox, style, yard);
        this.lineRoom(world, chunkBox, style);
        this.buildFireplace(world, chunkBox, style, layout);
        this.buildEntrance(world, chunkBox, random, style, layout);
        this.buildGrowth(world, chunkBox, style, seed, tops);

        if (style.accent() == HutStyle.Accent.SWAMP || style.accent() == HutStyle.Accent.JUNGLE) {
            this.buildVines(world, chunkBox, seed, tops);
        }

        this.buildFurnishing(world, chunkBox, random, style, profile, layout);
        this.restoreSnow(world, chunkBox, yard);
        this.spawnHermit(world, chunkBox, profile);
    }

    private long layoutSeed(long worldSeed) {
        return worldSeed ^ this.boundingBox.minX() * X_MIX ^ this.boundingBox.minZ() * Z_MIX;
    }

    private int buildColumn(
            WorldGenLevel world,
            BoundingBox box,
            HutStyle style,
            Bulge bulge,
            long seed,
            int x,
            int z
    ) {
        boolean bulgedX = bulge == Bulge.LEFT ? x < CENTER_X : bulge == Bulge.RIGHT && x > CENTER_X;
        int dx = reach(x - CENTER_X, bulgedX);
        int dz = reach(z - CENTER_Z, bulge == Bulge.BACK && z > CENTER_Z);
        int ring = Math.max(dx, dz);
        int side = Math.min(dx, dz);

        if (ring > RIM || (ring == RIM && side >= WALL)) {
            return NO_MOUND;
        }

        BlockState top = style.top().defaultBlockState();
        int height = topHeight(ring, side) + shift(seed, x, z, ring);

        if (ring == RIM && bordersLining(x, z)) {
            height = Math.max(CEILING_Y - 1, height + 1);
        }

        this.generateAirBox(world, box, x, height + 1, z, x, TOP_Y, z);

        if (ring == RIM) {
            this.fillShellDownwards(world, box, style, x, height - 1, z);
            this.placeBlock(world, top, x, height, z, box);
            return height;
        }

        this.fillShellDownwards(world, box, style, x, -1, z);

        if (ring == WALL) {
            this.addShell(world, box, style, x, 0, height - 1, z);
            this.placeBlock(world, top, x, height, z, box);
            return height;
        }

        this.placeBlock(world, style.floor().defaultBlockState(), x, 0, z, box);
        this.generateAirBox(world, box, x, 1, z, x, CEILING_Y - 1, z);
        this.addShell(world, box, style, x, CEILING_Y, height - 1, z);
        this.placeBlock(world, top, x, height, z, box);
        return height;
    }

    private void fillShellDownwards(WorldGenLevel world, BoundingBox box, HutStyle style, int x, int y, int z) {
        BlockPos.MutableBlockPos pos = this.getWorldPos(x, y, z);

        if (!box.isInside(pos)) {
            return;
        }

        while (this.isReplaceableByStructures(world.getBlockState(pos)) && pos.getY() > world.getMinY() + 1) {
            world.setBlock(pos, style.shellAt(pos.getY()).defaultBlockState(), Block.UPDATE_CLIENTS);
            pos.move(Direction.DOWN);
        }
    }

    private void addShell(WorldGenLevel world, BoundingBox box, HutStyle style, int x, int minY, int maxY, int z) {
        for (int y = minY; y <= maxY; y++) {
            this.placeBlock(world, style.shellAt(this.getWorldY(y)).defaultBlockState(), x, y, z, box);
        }
    }

    private static int reach(int offset, boolean bulged) {
        int distance = Math.abs(offset);
        return bulged && distance > WALL ? distance - 1 : distance;
    }

    private static boolean bordersLining(int x, int z) {
        return isLined(x - 1, z) || isLined(x + 1, z) || isLined(x, z - 1) || isLined(x, z + 1);
    }

    private static boolean isLined(int x, int z) {
        boolean sideWall = Math.abs(x - CENTER_X) == WALL && Math.abs(z - CENTER_Z) <= ROOM;
        boolean endWall = Math.abs(x - CENTER_X) == ROOM && (z == DOOR_Z || z == BACK_Z);
        return sideWall || endWall;
    }

    private static int topHeight(int ring, int side) {
        if (ring == RIM) {
            return 2;
        }

        if (ring == WALL) {
            return side == WALL ? 3 : 4;
        }

        return ring == ROOM ? 5 : 6;
    }

    private static int shift(long seed, int x, int z, int ring) {
        boolean doorRim = z == CENTER_Z - RIM && Math.abs(x - CENTER_X) <= 1;

        if (doorRim || ring == WALL) {
            return 0;
        }

        int roll = (int) Math.floorMod(columnHash(seed, x, z), 4L);

        if (ring == RIM) {
            return roll == 0 ? -1 : roll == 1 ? 1 : 0;
        }

        return roll == 0 ? 1 : 0;
    }

    private static long columnHash(long seed, int x, int z) {
        long hash = (seed + x * 31L + z) * COLUMN_MIX;
        return hash ^ (hash >>> 29);
    }

    /// Reads the natural ground of the yard columns in this chunk before the hut changes them.
    private Yard sampleYard(WorldGenLevel world, BoundingBox box, HutStyle style) {
        Yard yard = new Yard(new Block[WIDTH][YARD_DEPTH], new Block[WIDTH][YARD_DEPTH], new BlockState[WIDTH][YARD_DEPTH]);
        for (int x = 0; x < WIDTH; x++) {
            for (int z = 0; z < YARD_DEPTH; z++) {
                this.sampleColumn(world, box, yard, x, z);
            }
        }

        Block commonTop = majority(yard.tops());
        Block commonSubsoil = majority(yard.subsoils());
        for (int x = 0; x < WIDTH; x++) {
            for (int z = 0; z < YARD_DEPTH; z++) {
                if (yard.tops()[x][z] == null) {
                    yard.tops()[x][z] = commonTop == null ? style.top() : commonTop;
                }

                if (yard.subsoils()[x][z] == null) {
                    yard.subsoils()[x][z] = commonSubsoil;
                }
            }
        }
        return yard;
    }

    private void sampleColumn(WorldGenLevel world, BoundingBox box, Yard yard, int x, int z) {
        BlockPos.MutableBlockPos pos = this.getWorldPos(x, TOP_Y, z);

        if (!box.isInside(pos)) {
            return;
        }

        int lowestY = Math.max(world.getMinY(), this.getWorldPos(x, GROUND_Y - YARD_SCAN_BELOW, z).getY());
        BlockState snow = null;
        while (pos.getY() > lowestY) {
            BlockState state = world.getBlockState(pos);

            if (!state.getFluidState().isEmpty()) {
                return;
            }

            if (state.is(Blocks.SNOW)) {
                snow = state;
            } else if (!isCover(world, pos, state)) {
                yard.tops()[x][z] = groundOf(state);
                yard.subsoils()[x][z] = groundOf(world.getBlockState(pos.move(Direction.DOWN)));
                yard.snow()[x][z] = snow;
                return;
            }

            pos.move(Direction.DOWN);
        }
    }

    private static boolean isCover(WorldGenLevel world, BlockPos pos, BlockState state) {
        return state.canBeReplaced() || state.is(BlockTags.LEAVES) || state.getCollisionShape(world, pos).isEmpty();
    }

    private static Block groundOf(BlockState state) {
        boolean ground = state.is(BlockTags.SUBSTRATE_OVERWORLD)
                || state.is(BlockTags.SAND)
                || state.is(BlockTags.TERRACOTTA)
                || state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(Blocks.GRAVEL)
                || state.is(Blocks.SNOW_BLOCK)
                || state.is(Blocks.CLAY)
                || state.is(Blocks.PACKED_MUD);
        return ground && !state.hasBlockEntity() ? state.getBlock() : null;
    }

    private static Block majority(Block[][] blocks) {
        List<Block> found = Arrays.stream(blocks)
                .flatMap(Arrays::stream)
                .filter(Objects::nonNull)
                .toList();
        Block best = null;
        int bestCount = 0;
        for (Block candidate : found) {
            int count = Collections.frequency(found, candidate);

            if (count > bestCount) {
                best = candidate;
                bestCount = count;
            }
        }
        return best;
    }

    private void buildYard(WorldGenLevel world, BoundingBox box, HutStyle style, Yard yard) {
        for (int x = 0; x < WIDTH; x++) {
            for (int z = 0; z < YARD_DEPTH; z++) {
                this.generateAirBox(world, box, x, WALK_Y, z, x, TOP_Y, z);
                this.placeBlock(world, yard.tops()[x][z].defaultBlockState(), x, GROUND_Y, z, box);
                Block subsoil = yard.subsoils()[x][z];

                if (subsoil == null) {
                    this.fillShellDownwards(world, box, style, x, GROUND_Y - 1, z);
                } else {
                    this.fillColumnDown(world, subsoil.defaultBlockState(), x, GROUND_Y - 1, z, box);
                }
            }
        }
    }

    private void restoreSnow(WorldGenLevel world, BoundingBox box, Yard yard) {
        for (int x = 0; x < WIDTH; x++) {
            for (int z = 0; z < YARD_DEPTH; z++) {
                BlockState snow = yard.snow()[x][z];
                BlockState ground = this.getBlock(world, x, GROUND_Y, z, box);
                boolean free = ground.is(yard.tops()[x][z]) && this.getBlock(world, x, WALK_Y, z, box).isAir();

                if (snow == null || !free) {
                    continue;
                }

                if (ground.hasProperty(BlockStateProperties.SNOWY)) {
                    this.placeBlock(world, ground.setValue(BlockStateProperties.SNOWY, true), x, GROUND_Y, z, box);
                }

                this.placeBlock(world, snow, x, WALK_Y, z, box);
            }
        }
    }

    private void lineRoom(WorldGenLevel world, BoundingBox box, HutStyle style) {
        BlockState lining = style.lining().defaultBlockState();
        BlockState pillar = withAxis(style.frame().defaultBlockState(), Direction.Axis.Y);
        BlockState beam = withAxis(style.frame().defaultBlockState(), Direction.Axis.X);
        for (int y = 1; y < CEILING_Y; y++) {
            for (int z = CENTER_Z - ROOM; z <= CENTER_Z + ROOM; z++) {
                this.placeBlock(world, lining, CENTER_X - WALL, y, z, box);
                this.placeBlock(world, lining, CENTER_X + WALL, y, z, box);
            }

            for (int x : new int[]{CENTER_X - ROOM, CENTER_X + ROOM}) {
                this.placeBlock(world, lining, x, y, DOOR_Z, box);
                this.placeBlock(world, lining, x, y, BACK_Z, box);
                this.placeBlock(world, pillar, x, y, CENTER_Z - ROOM, box);
                this.placeBlock(world, pillar, x, y, CENTER_Z + ROOM, box);
            }
        }

        for (int x = CENTER_X - ROOM; x <= CENTER_X + ROOM; x++) {
            for (int z = CENTER_Z - ROOM; z <= CENTER_Z + ROOM; z++) {
                boolean beamRow = Math.abs(z - CENTER_Z) == 1;
                this.placeBlock(world, beamRow ? beam : lining, x, CEILING_Y, z, box);
            }
        }
    }

    private void buildFireplace(WorldGenLevel world, BoundingBox box, HutStyle style, RandomSource layout) {
        BlockState hearth = style.hearth().defaultBlockState();
        BlockState stairs = style.hearthStairs().defaultBlockState();
        for (int x = CENTER_X - 1; x <= CENTER_X + 1; x++) {
            for (int z = BACK_Z; z <= FLUE_Z + 1; z++) {
                boolean solid = z == BACK_Z || (x == CENTER_X && z == FLUE_Z);
                this.fillColumnDown(world, hearth, x, -1, z, box);
                this.generateBox(world, box, x, 0, z, x, HEARTH_TOP_Y, z, hearth, hearth, false);
                this.placeBlock(world, solid ? hearth : hearthStair(stairs, x, z), x, HEARTH_TOP_Y + 1, z, box);
            }
        }
        this.placeBlock(world, hearth, CENTER_X, HEARTH_TOP_Y + 2, FLUE_Z, box);

        this.generateAirBox(world, box, CENTER_X, 1, BACK_Z, CENTER_X, 2, BACK_Z);
        this.generateAirBox(world, box, CENTER_X, 2, FLUE_Z, CENTER_X, CEILING_Y - 1, FLUE_Z);
        BlockState fire = Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        this.placeBlock(world, fire, CENTER_X, 1, FLUE_Z, box);
        this.buildChimney(world, box, style, fire, layout.nextBoolean() ? 1 : -1);
    }

    private static BlockState hearthStair(BlockState stairs, int x, int z) {
        Direction toFlueX = x < CENTER_X ? Direction.EAST : Direction.WEST;

        if (z == FLUE_Z) {
            return stairs.setValue(StairBlock.FACING, toFlueX);
        }

        Direction facing = Direction.SOUTH;
        BlockState stair = stairs.setValue(StairBlock.FACING, facing);

        if (x == CENTER_X) {
            return stair;
        }

        StairsShape shape = toFlueX == facing.getCounterClockWise() ? StairsShape.OUTER_LEFT : StairsShape.OUTER_RIGHT;
        return stair.setValue(StairBlock.SHAPE, shape);
    }

    private void buildChimney(WorldGenLevel world, BoundingBox box, HutStyle style, BlockState fire, int step) {
        int topX = CENTER_X + step;
        int fireY = STACK_Y + 3;
        Direction toTop = step > 0 ? Direction.EAST : Direction.WEST;
        BlockState wall = style.chimney().defaultBlockState().setValue(WallBlock.UP, true);
        this.placeBlock(world, wall, CENTER_X, STACK_Y, FLUE_Z, box);
        this.placeBlock(world, withLowSide(wall, toTop), CENTER_X, STACK_Y + 1, FLUE_Z, box);
        this.placeBlock(world, withLowSide(wall, toTop.getOpposite()), topX, STACK_Y + 1, FLUE_Z, box);
        this.placeBlock(world, wall, topX, STACK_Y + 2, FLUE_Z, box);
        this.placeBlock(world, fire, topX, fireY, FLUE_Z, box);

        BlockState trapdoor = style.trapdoor().defaultBlockState().setValue(TrapDoorBlock.OPEN, true);
        this.placeBlock(world, trapdoor.setValue(TrapDoorBlock.FACING, Direction.WEST), topX - 1, fireY, FLUE_Z, box);
        this.placeBlock(world, trapdoor.setValue(TrapDoorBlock.FACING, Direction.EAST), topX + 1, fireY, FLUE_Z, box);
        this.placeBlock(world, trapdoor.setValue(TrapDoorBlock.FACING, Direction.NORTH), topX, fireY, FLUE_Z + 1, box);
        this.placeBlock(world, trapdoor.setValue(TrapDoorBlock.FACING, Direction.SOUTH), topX, fireY, FLUE_Z - 1, box);
    }

    private static BlockState withLowSide(BlockState wall, Direction side) {
        return wall.setValue(side == Direction.EAST ? WallBlock.EAST : WallBlock.WEST, WallSide.LOW);
    }

    private void buildEntrance(
            WorldGenLevel world,
            BoundingBox box,
            RandomSource random,
            HutStyle style,
            RandomSource layout
    ) {
        BlockState frame = withAxis(style.frame().defaultBlockState(), Direction.Axis.Y);
        this.generateAirBox(world, box, CENTER_X, 1, DOOR_Z - 1, CENTER_X, CEILING_Y - 1, DOOR_Z - 1);
        this.fillShellDownwards(world, box, style, CENTER_X, -1, DOOR_Z - 1);
        this.placeBlock(world, style.floor().defaultBlockState(), CENTER_X, 0, DOOR_Z - 1, box);

        this.generateBox(world, box, CENTER_X - 1, 1, DOOR_Z, CENTER_X - 1, 3, DOOR_Z, frame, frame, false);
        this.generateBox(world, box, CENTER_X + 1, 1, DOOR_Z, CENTER_X + 1, 3, DOOR_Z, frame, frame, false);
        this.placeBlock(world, frame, CENTER_X, 3, DOOR_Z, box);
        BlockState door = style.door().defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
        this.placeBlock(world, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), CENTER_X, 1, DOOR_Z, box);
        this.placeBlock(world, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), CENTER_X, 2, DOOR_Z, box);
        this.placeBlock(world, style.planks().defaultBlockState(), CENTER_X, 0, DOOR_Z, box);
        this.buildPorch(world, box, style);

        if (style.accent() == HutStyle.Accent.PALE_GARDEN) {
            this.buildHangingMoss(world, box);
        }

        for (int z = 0; z < PORCH_Z; z++) {
            this.placeBlock(world, pathBlock(style, layout), CENTER_X, GROUND_Y, z, box);
        }
        this.placeBlock(world, pathBlock(style, layout), CENTER_X + (layout.nextBoolean() ? 1 : -1), GROUND_Y, 0, box);

        int lightSide = layout.nextBoolean() ? 1 : -1;
        int woodSide = -lightSide;
        BlockState light = layout.nextBoolean() ? Blocks.LANTERN.defaultBlockState()
                : Blocks.WALL_TORCH.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        this.placeBlock(world, light, CENTER_X + lightSide, CEILING_Y - 1, DOOR_Z - 1, box);

        boolean raisedBed = style.accent() != HutStyle.Accent.SNOW && layout.nextBoolean();

        if (raisedBed && style.accent() == HutStyle.Accent.BADLANDS) {
            BlockState upright = Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP);
            this.addLootBarrel(world, box, random, upright, CENTER_X + 4 * woodSide, WALK_Y, 2);
            this.buildAccent(world, box, style, layout, woodSide);
        } else if (raisedBed) {
            this.buildRaisedBed(world, box, style, woodSide, layout);

            if (style.accent() == HutStyle.Accent.JUNGLE || style.accent() == HutStyle.Accent.PALE_GARDEN) {
                this.buildAccent(world, box, style, layout, lightSide);
            }
        } else {
            this.buildWoodpile(world, box, style, woodSide);
            this.buildAccent(world, box, style, layout, woodSide);
        }

        if (style.accent() == HutStyle.Accent.JUNGLE) {
            BlockState cocoa = Blocks.COCOA.defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                    .setValue(CocoaBlock.AGE, layout.nextInt(CocoaBlock.MAX_AGE + 1));
            this.growPlant(world, box, cocoa, CENTER_X + woodSide, CEILING_Y - 1, DOOR_Z - 1);
        }
    }

    private void buildPorch(WorldGenLevel world, BoundingBox box, HutStyle style) {
        BlockState footing = style.planks().defaultBlockState();
        BlockState post = style.fence().defaultBlockState();
        BlockState slab = style.slab().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState edge = style.trapdoor()
                .defaultBlockState()
                .setValue(TrapDoorBlock.HALF, Half.BOTTOM)
                .setValue(TrapDoorBlock.FACING, Direction.SOUTH);
        for (int x = CENTER_X - 1; x <= CENTER_X + 1; x++) {
            this.fillShellDownwards(world, box, style, x, 0, PORCH_Z);

            if (x == CENTER_X) {
                this.placeBlock(world, slab, x, 1, PORCH_Z, box);
            } else {
                this.placeBlock(world, footing, x, 1, PORCH_Z, box);
                for (int y = 2; y < CEILING_Y; y++) {
                    this.addBarePost(world, post, x, y, PORCH_Z, box);
                }
            }

            this.placeBlock(world, slab, x, CEILING_Y, DOOR_Z - 1, box);
        }

        for (int x = CENTER_X - 2; x <= CENTER_X + 2; x++) {
            this.placeBlock(world, edge, x, CEILING_Y, PORCH_Z, box);
        }
    }

    private void buildHangingMoss(WorldGenLevel world, BoundingBox box) {
        BlockState moss = Blocks.PALE_HANGING_MOSS.defaultBlockState();
        for (int x : new int[]{CENTER_X - 2, CENTER_X + 2}) {
            this.growPlant(world, box, moss, x, CEILING_Y - 1, PORCH_Z);
        }
    }

    /// Vanilla post-processing connects fences to the mound, so this post is placed bare.
    private void addBarePost(WorldGenLevel world, BlockState post, int x, int y, int z, BoundingBox box) {
        BlockPos pos = this.getWorldPos(x, y, z);

        if (box.isInside(pos)) {
            world.setBlock(pos, this.orient(post), Block.UPDATE_CLIENTS);
        }
    }

    private void buildWoodpile(WorldGenLevel world, BoundingBox box, HutStyle style, int woodSide) {
        int x = CENTER_X + 4 * woodSide;
        BlockState lying = withAxis(style.log().defaultBlockState(), Direction.Axis.Z);
        for (int z = 2; z <= 3; z++) {
            this.placeBlock(world, lying, x, WALK_Y, z, box);
        }
    }

    private void buildRaisedBed(
            WorldGenLevel world,
            BoundingBox box,
            HutStyle style,
            int woodSide,
            RandomSource layout
    ) {
        BlockState trapdoor = style.trapdoor().defaultBlockState().setValue(TrapDoorBlock.OPEN, true);
        Direction out = woodSide > 0 ? Direction.EAST : Direction.WEST;
        BlockState innerBorder = trapdoor.setValue(TrapDoorBlock.FACING, out.getOpposite());
        BlockState outerBorder = trapdoor.setValue(TrapDoorBlock.FACING, out);
        int innerX = CENTER_X + 3 * woodSide;
        int outerX = CENTER_X + 4 * woodSide;
        List<Block> crops = style.crops();
        int first = layout.nextInt(crops.size());
        for (int z = 1; z <= 2; z++) {
            int index = z == 1 || crops.size() == 1 ? first : otherIndex(first, crops.size(), layout);
            this.plantBedRow(world, box, crops.get(index), innerX, outerX, z, layout);
            this.placeBlock(world, innerBorder, innerX - woodSide, WALK_Y, z, box);
            this.placeBlock(world, outerBorder, outerX + woodSide, WALK_Y, z, box);
        }

        for (int x : new int[]{innerX, outerX}) {
            this.placeBlock(world, trapdoor.setValue(TrapDoorBlock.FACING, Direction.SOUTH), x, WALK_Y, 0, box);
            this.placeBlock(world, trapdoor.setValue(TrapDoorBlock.FACING, Direction.NORTH), x, WALK_Y, 3, box);
        }
    }

    private static int otherIndex(int taken, int size, RandomSource layout) {
        return (taken + 1 + layout.nextInt(size - 1)) % size;
    }

    /// A stem row keeps its outer cell empty for the fruit.
    private void plantBedRow(
            WorldGenLevel world,
            BoundingBox box,
            Block crop,
            int innerX,
            int outerX,
            int z,
            RandomSource layout
    ) {
        if (crop instanceof SugarCaneBlock) {
            this.placeBlock(world, Blocks.WATER.defaultBlockState(), outerX, WALK_Y, z, box);
            this.growPlant(world, box, Blocks.LILY_PAD.defaultBlockState(), outerX, WALK_Y + 1, z);
            this.placeBlock(world, Blocks.MUD.defaultBlockState(), innerX, WALK_Y, z, box);
            int height = layout.nextIntBetweenInclusive(1, 2);
            for (int y = 1; y <= height; y++) {
                this.growPlant(world, box, crop.defaultBlockState(), innerX, WALK_Y + y, z);
            }
            return;
        }

        if (crop instanceof MushroomBlock) {
            for (int x : new int[]{innerX, outerX}) {
                this.growPlant(world, box, plantState(crop, layout), x, WALK_Y + 1, z);
            }
            return;
        }

        BlockState farmland = Blocks.FARMLAND.defaultBlockState()
                .setValue(FarmlandBlock.MOISTURE, FarmlandBlock.MAX_MOISTURE);
        for (int x : new int[]{innerX, outerX}) {
            this.placeBlock(world, farmland, x, WALK_Y, z, box);

            if (x == innerX || !(crop instanceof StemBlock)) {
                this.placeBlock(world, cropState(crop, layout), x, WALK_Y + 1, z, box);
            }
        }
    }

    private static BlockState cropState(Block crop, RandomSource layout) {
        if (crop instanceof CropBlock cropBlock) {
            return cropBlock.getStateForAge(layout.nextInt(cropBlock.getMaxAge() + 1));
        }

        BlockState state = crop.defaultBlockState();

        if (!state.hasProperty(BlockStateProperties.AGE_7)) {
            return state;
        }

        return state.setValue(BlockStateProperties.AGE_7, layout.nextInt(BlockStateProperties.MAX_AGE_7 + 1));
    }

    private void buildAccent(WorldGenLevel world, BoundingBox box, HutStyle style, RandomSource layout, int woodSide) {
        int outerX = CENTER_X + 3 * woodSide;
        int innerX = CENTER_X + 2 * woodSide;
        int[][] cells = {{outerX, 0}, {innerX, 1}};
        switch (style.accent()) {
            case CACTUS -> this.placeBlock(world, Blocks.POTTED_CACTUS.defaultBlockState(), outerX, WALK_Y, 0, box);
            case HAY -> this.placeBlock(world, Blocks.HAY_BLOCK.defaultBlockState(), outerX, WALK_Y, 0, box);
            case SWAMP -> {
                this.growPlant(world, box, plantState(Blocks.RED_MUSHROOM, layout), outerX, WALK_Y, 0);
                this.placeBlock(world, Blocks.WATER.defaultBlockState(), innerX, GROUND_Y, 1, box);
                this.growPlant(world, box, Blocks.LILY_PAD.defaultBlockState(), innerX, WALK_Y, 1);
            }
            case JUNGLE -> {
                this.buildBamboo(world, box, outerX, 0, layout.nextIntBetweenInclusive(3, 5));
                this.buildBamboo(world, box, innerX, 1, layout.nextIntBetweenInclusive(3, 4));
            }
            case BADLANDS -> {
                int height = layout.nextIntBetweenInclusive(1, 2);
                for (int y = 0; y < height; y++) {
                    this.growPlant(world, box, Blocks.CACTUS.defaultBlockState(), outerX, WALK_Y + y, 0);
                }
                this.growPlant(world, box, Blocks.DEAD_BUSH.defaultBlockState(), innerX, WALK_Y, 1);
            }
            default -> {
                for (int[] cell : cells) {
                    if (style.accent() == HutStyle.Accent.MUSHROOMS) {
                        this.placeBlock(world, Blocks.PODZOL.defaultBlockState(), cell[0], GROUND_Y, cell[1], box);
                    }

                    this.placeBlock(world, accentPlant(style.accent(), layout), cell[0], WALK_Y, cell[1], box);
                }
            }
        }
    }

    private void buildBamboo(WorldGenLevel world, BoundingBox box, int x, int z, int height) {
        BlockState stalk = Blocks.BAMBOO.defaultBlockState()
                .setValue(BambooStalkBlock.AGE, 1)
                .setValue(BambooStalkBlock.LEAVES, BambooLeaves.NONE)
                .setValue(BambooStalkBlock.STAGE, 0);
        BlockState leafy = stalk.setValue(BambooStalkBlock.LEAVES, BambooLeaves.LARGE);
        for (int i = 0; i < height; i++) {
            BlockState piece = switch (height - 1 - i) {
                case 0 -> leafy.setValue(BambooStalkBlock.STAGE, 1);
                case 1 -> leafy;
                case 2 -> stalk.setValue(BambooStalkBlock.LEAVES, BambooLeaves.SMALL);
                default -> stalk;
            };

            if (!this.growPlant(world, box, piece, x, WALK_Y + i, z)) {
                return;
            }
        }
    }

    private static BlockState accentPlant(HutStyle.Accent accent, RandomSource layout) {
        return switch (accent) {
            case FERNS -> Blocks.FERN.defaultBlockState();
            case MUSHROOMS -> plantState(Blocks.RED_MUSHROOM, layout);
            case PETALS -> plantState(Blocks.PINK_PETALS, layout);
            case SNOW -> Blocks.SNOW.defaultBlockState().setValue(BlockStateProperties.LAYERS, layout.nextIntBetweenInclusive(1, 3));
            case PALE_GARDEN -> Blocks.CLOSED_EYEBLOSSOM.defaultBlockState();
            default -> {
                Block[] flowers = {Blocks.POPPY, Blocks.DANDELION, Blocks.CORNFLOWER, Blocks.AZURE_BLUET};
                yield flowers[layout.nextInt(flowers.length)].defaultBlockState();
            }
        };
    }

    private static BlockState plantState(Block plant, RandomSource random) {
        if (plant instanceof MushroomBlock) {
            return (random.nextBoolean() ? Blocks.RED_MUSHROOM : Blocks.BROWN_MUSHROOM).defaultBlockState();
        }

        BlockState state = plant.defaultBlockState();

        if (state.hasProperty(BlockStateProperties.FLOWER_AMOUNT)) {
            return state
                    .setValue(BlockStateProperties.FLOWER_AMOUNT, random.nextIntBetweenInclusive(1, 4))
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.Plane.HORIZONTAL.getRandomDirection(random));
        }

        return state;
    }

    private static BlockState pathBlock(HutStyle style, RandomSource layout) {
        return (layout.nextInt(3) == 0 ? style.pathAlt() : style.path()).defaultBlockState();
    }

    private void buildGrowth(
            WorldGenLevel world,
            BoundingBox box,
            HutStyle style,
            long seed,
            int[][] tops
    ) {
        BlockState leaves = style.leaves().defaultBlockState();
        for (int x = 0; x < WIDTH; x++) {
            for (int z = 0; z < DEPTH; z++) {
                int y = tops[x][z] + 1;
                boolean open = tops[x][z] != NO_MOUND && y <= TOP_Y && !keepsClear(x, z);

                if (!open || !this.getBlock(world, x, y, z, box).isAir()) {
                    continue;
                }

                RandomSource column = RandomSource.create(columnHash(seed, x, z) ^ GROWTH_MIX);
                int roll = column.nextInt(100);
                boolean leafRoll = roll < LEAVES_CHANCE;
                boolean plantRoll = !leafRoll && roll < LEAVES_CHANCE + PLANT_CHANCE;
                boolean flowerRoll = !leafRoll && !plantRoll && roll < LEAVES_CHANCE + PLANT_CHANCE + FLOWER_CHANCE;

                if (leafRoll && style.leaves() != Blocks.AIR) {
                    this.placeBlock(world, leaves.setValue(LeavesBlock.PERSISTENT, true), x, y, z, box);
                } else if (plantRoll && style.plant() != Blocks.AIR) {
                    this.growPlant(world, box, plantState(style.plant(), column), x, y, z);
                } else if (flowerRoll) {
                    this.growPlant(world, box, biomeFlower(world, box, this.getWorldPos(x, y, z), column), x, y, z);
                }
            }
        }
    }

    private static BlockState biomeFlower(WorldGenLevel world, BoundingBox box, BlockPos pos, RandomSource random) {
        BlockState none = Blocks.AIR.defaultBlockState();

        if (!box.isInside(pos)) {
            return none;
        }

        List<ConfiguredFeature<?, ?>> flowers = world.getBiome(pos).value().getGenerationSettings().getBoneMealFeatures();

        if (flowers.isEmpty() || !(flowers.get(0).config() instanceof SimpleBlockConfiguration single)) {
            return none;
        }

        BlockState flower = single.toPlace().getState(world, random, pos);
        return flower.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) ? none : flower;
    }

    private static boolean keepsClear(int x, int z) {
        return Math.abs(x - CENTER_X) <= 2 && (z >= BACK_Z - 1 || z <= DOOR_Z);
    }

    private boolean growPlant(WorldGenLevel world, BoundingBox box, BlockState plant, int x, int y, int z) {
        BlockPos pos = this.getWorldPos(x, y, z);

        if (plant.isAir() || !box.isInside(pos)) {
            return false;
        }

        if (plant.getBlock() instanceof MushroomBlock) {
            this.placeBlock(world, Blocks.PODZOL.defaultBlockState(), x, y - 1, z, box);
        }

        if (!this.orient(plant).canSurvive(world, pos)) {
            return false;
        }

        this.placeBlock(world, plant, x, y, z, box);
        return true;
    }

    private void buildVines(WorldGenLevel world, BoundingBox box, long seed, int[][] tops) {
        for (int x = 0; x < WIDTH; x++) {
            for (int z = 0; z < DEPTH; z++) {
                if (tops[x][z] == NO_MOUND) {
                    continue;
                }

                RandomSource column = RandomSource.create(columnHash(seed, x, z) ^ VINE_MIX);
                for (Direction out : Direction.Plane.HORIZONTAL) {
                    // Local +z points north in this piece.
                    int nx = x + out.getStepX();
                    int nz = z - out.getStepZ();
                    boolean inside = nx >= 0 && nx < WIDTH && nz >= 0 && nz < DEPTH;
                    boolean lower = inside && tops[nx][nz] < tops[x][z];

                    if (column.nextInt(100) >= VINE_CHANCE || !lower || keepsClear(nx, nz)) {
                        continue;
                    }

                    BlockState vine = Blocks.VINE.defaultBlockState()
                            .setValue(VineBlock.getPropertyForFace(out.getOpposite()), true);
                    int length = column.nextIntBetweenInclusive(1, 2);
                    for (int y = tops[x][z]; y > tops[x][z] - length; y--) {
                        boolean free = this.getBlock(world, nx, y, nz, box).isAir();

                        if (!free || !this.growPlant(world, box, vine, nx, y, nz)) {
                            break;
                        }
                    }
                }
            }
        }
    }

    private void buildFurnishing(
            WorldGenLevel world,
            BoundingBox box,
            RandomSource random,
            HutStyle style,
            HermitProfile profile,
            RandomSource layout
    ) {
        BlockState lantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        this.placeBlock(world, lantern, CENTER_X, CEILING_Y - 1, CENTER_Z, box);

        BlockState carpet = style.carpet().defaultBlockState();
        int carpetWidth = layout.nextIntBetweenInclusive(2, 3);
        int carpetDepth = layout.nextIntBetweenInclusive(2, 3);
        int carpetX = CENTER_X - 1 + layout.nextInt(4 - carpetWidth);
        int carpetZ = CENTER_Z - 1 + layout.nextInt(4 - carpetDepth);
        for (int x = carpetX; x < carpetX + carpetWidth; x++) {
            for (int z = carpetZ; z < carpetZ + carpetDepth; z++) {
                this.placeBlock(world, carpet, x, 1, z, box);
            }
        }

        int bedSide = layout.nextBoolean() ? -1 : 1;
        int bedX = CENTER_X + ROOM * bedSide;
        BlockState bed = style.bed().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        this.placeBlock(world, bed.setValue(BlockStateProperties.BED_PART, BedPart.FOOT), bedX, 1, CENTER_Z, box);
        this.placeBlock(world, bed.setValue(BlockStateProperties.BED_PART, BedPart.HEAD), bedX, 1, CENTER_Z + 1, box);

        List<Slot> slots = freeSlots(bedSide);
        for (int i = slots.size() - 1; i > 0; i--) {
            slots.set(i, slots.set(layout.nextInt(i + 1), slots.get(i)));
        }

        Slot station = slots.get(0);
        BlockState workstation = facingInto(profile.workstation().defaultBlockState(), station.into());
        this.placeBlock(world, workstation, station.x(), 1, station.z(), box);

        Slot chestSlot = slots.get(1);
        BlockState chest = Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, chestSlot.into());
        BlockPos chestPos = this.getWorldPos(chestSlot.x(), 1, chestSlot.z());
        this.createChest(world, box, random, chestPos, BuiltInLootTables.VILLAGE_PLAINS_HOUSE, this.orient(chest));

        Slot barrel = slots.get(2);
        BlockState upright = Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP);
        this.addLootBarrel(world, box, random, upright, barrel.x(), 1, barrel.z());
        this.placeBlock(world, style.pottedPlant().defaultBlockState(), barrel.x(), 2, barrel.z(), box);

        Slot touch = slots.get(3);
        BlockState candle = Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.LIT, true);
        BlockState touchBlock = facingInto(professionTouch(profile, layout), touch.into());

        if (touchBlock.is(Blocks.BARREL)) {
            this.addLootBarrel(world, box, random, touchBlock, touch.x(), 1, touch.z());
        } else {
            this.placeBlock(world, touchBlock, touch.x(), 1, touch.z(), box);
        }

        this.placeBlock(world, candle, touch.x(), 2, touch.z(), box);
    }

    private void addLootBarrel(
            WorldGenLevel world,
            BoundingBox box,
            RandomSource random,
            BlockState barrel,
            int x,
            int y,
            int z
    ) {
        BlockPos pos = this.getWorldPos(x, y, z);
        this.placeBlock(world, barrel, x, y, z, box);

        if (box.isInside(pos)) {
            RandomizableContainer.setBlockEntityLootTable(world, random, pos, BARREL_LOOT);
        }
    }

    private static List<Slot> freeSlots(int bedSide) {
        int otherX = CENTER_X - ROOM * bedSide;
        Direction otherInto = bedSide < 0 ? Direction.WEST : Direction.EAST;
        Direction bedInto = otherInto.getOpposite();
        List<Slot> slots = new ArrayList<>();
        for (int z = CENTER_Z - 1; z <= CENTER_Z + 1; z++) {
            slots.add(new Slot(otherX, z, otherInto));
        }

        slots.add(new Slot(CENTER_X + ROOM * bedSide, CENTER_Z - 1, bedInto));
        for (int x : new int[]{CENTER_X - 1, CENTER_X + 1}) {
            slots.add(new Slot(x, CENTER_Z - ROOM, Direction.NORTH));
            slots.add(new Slot(x, CENTER_Z + ROOM, Direction.SOUTH));
        }
        return slots;
    }

    private static BlockState professionTouch(HermitProfile profile, RandomSource layout) {
        if (profile.profession() == VillagerProfession.LIBRARIAN || profile.profession() == VillagerProfession.CLERIC) {
            return Blocks.BOOKSHELF.defaultBlockState();
        }

        return (layout.nextBoolean() ? Blocks.BARREL : Blocks.CRAFTING_TABLE).defaultBlockState();
    }

    private static BlockState facingInto(BlockState state, Direction into) {
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, into);
        }

        if (state.hasProperty(BlockStateProperties.FACING)) {
            state = state.setValue(BlockStateProperties.FACING, into);
        }

        if (state.hasProperty(BlockStateProperties.ATTACH_FACE)) {
            state = state.setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR);
        }

        return state;
    }

    private static BlockState withAxis(BlockState state, Direction.Axis axis) {
        return state.hasProperty(BlockStateProperties.AXIS) ? state.setValue(BlockStateProperties.AXIS, axis) : state;
    }

    private BlockState orient(BlockState state) {
        return state.mirror(this.getMirror()).rotate(this.getRotation());
    }

    private void spawnHermit(WorldGenLevel world, BoundingBox box, HermitProfile profile) {
        if (this.hermitSpawned || !HermitHutsConfig.get().enabled) {
            return;
        }

        BlockPos pos = this.getWorldPos(CENTER_X, 1, CENTER_Z);

        if (!box.isInside(pos)) {
            return;
        }

        this.hermitSpawned = true;

        Villager hermit = EntityTypes.VILLAGER.create(world.getLevel(), EntitySpawnReason.STRUCTURE);

        if (hermit == null) {
            HermitHuts.LOGGER.error("Could not create the hermit villager");
            return;
        }

        hermit.setPersistenceRequired();
        hermit.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.0F, 0.0F);
        hermit.finalizeSpawn(world, world.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
        hermit.setVillagerData(hermit.getVillagerData()
                .withType(world.registryAccess(), VillagerType.byBiome(world.getBiome(pos)))
                .withProfession(world.registryAccess(), profile.profession())
                .withLevel(1));
        hermit.setCustomName(Component.literal(profile.name()));
        hermit.setCustomNameVisible(HermitHutsConfig.get().nameVisible);
        hermit.addTag(PENDING_TAG);
        hermit.setHomeTo(this.boundingBox.getCenter(), this.homeRadius());
        world.addFreshEntityWithPassengers(hermit);
    }

    /// Horizontal half diagonal of the hut box, rounded up.
    private int homeRadius() {
        return Math.max(1, (int) Math.ceil(Math.hypot(this.boundingBox.getXSpan(), this.boundingBox.getZSpan()) / 2.0));
    }
}
