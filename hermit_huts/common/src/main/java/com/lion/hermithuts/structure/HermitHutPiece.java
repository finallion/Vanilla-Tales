package com.lion.hermithuts.structure;

import com.lion.hermithuts.HermitHuts;
import com.lion.hermithuts.config.HermitHutsConfig;
import net.minecraft.block.BambooBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CocoaBlock;
import net.minecraft.block.CropBlock;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.FarmlandBlock;
import net.minecraft.block.LanternBlock;
import net.minecraft.block.LeavesBlock;
import net.minecraft.block.MushroomPlantBlock;
import net.minecraft.block.SlabBlock;
import net.minecraft.block.StairsBlock;
import net.minecraft.block.StemBlock;
import net.minecraft.block.SugarCaneBlock;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.block.VineBlock;
import net.minecraft.block.WallBlock;
import net.minecraft.block.enums.BambooLeaves;
import net.minecraft.block.enums.BedPart;
import net.minecraft.block.enums.BlockFace;
import net.minecraft.block.enums.BlockHalf;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.block.enums.SlabType;
import net.minecraft.block.enums.StairShape;
import net.minecraft.block.enums.WallShape;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.inventory.LootableInventory;
import net.minecraft.loot.LootTable;
import net.minecraft.loot.LootTables;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.state.property.Properties;
import net.minecraft.structure.ShiftableStructurePiece;
import net.minecraft.structure.StructureContext;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.village.VillagerProfession;
import net.minecraft.village.VillagerType;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.feature.ConfiguredFeature;
import net.minecraft.world.gen.feature.RandomPatchFeatureConfig;
import net.minecraft.world.gen.feature.SimpleBlockFeatureConfig;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class HermitHutPiece extends ShiftableStructurePiece {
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
    private static final RegistryKey<LootTable> BARREL_LOOT = RegistryKey.of(RegistryKeys.LOOT_TABLE, Identifier.of(HermitHuts.MOD_ID, "chests/hermit_barrel"));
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

    public HermitHutPiece(NbtCompound nbt) {
        super(HermitHutStructures.PIECE_TYPE, nbt);
        this.hermitSpawned = nbt.getBoolean(SPAWNED_KEY, false);
    }

    @Override
    protected void writeNbt(StructureContext context, NbtCompound nbt) {
        super.writeNbt(context, nbt);
        nbt.putBoolean(SPAWNED_KEY, this.hermitSpawned);
    }

    private BlockPos column(int x, int z) {
        return this.offsetPos(x, 0, z).toImmutable();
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
    public void generate(
            StructureWorldAccess world,
            StructureAccessor structureAccessor,
            ChunkGenerator chunkGenerator,
            Random random,
            BlockBox chunkBox,
            ChunkPos chunkPos,
            BlockPos pivot
    ) {
        if (!this.adjustToAverageHeight(world, chunkBox, SINK)) {
            return;
        }

        BlockPos center = this.offsetPos(CENTER_X, 1, CENTER_Z);
        HutStyle style = HutStyle.at(world.getBiome(center), center, world.getSeaLevel());
        Yard yard = this.sampleYard(world, chunkBox, style);
        HermitProfile profile = HermitProfile.at(this.boundingBox.getMinX(), this.boundingBox.getMinZ());
        long seed = this.layoutSeed(world.getSeed());
        Random layout = Random.create(seed);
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
        return worldSeed ^ this.boundingBox.getMinX() * X_MIX ^ this.boundingBox.getMinZ() * Z_MIX;
    }

    private int buildColumn(
            StructureWorldAccess world,
            BlockBox box,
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

        BlockState top = style.top().getDefaultState();
        int height = topHeight(ring, side) + shift(seed, x, z, ring);

        if (ring == RIM && bordersLining(x, z)) {
            height = Math.max(CEILING_Y - 1, height + 1);
        }

        this.fill(world, box, x, height + 1, z, x, TOP_Y, z);

        if (ring == RIM) {
            this.fillShellDownwards(world, box, style, x, height - 1, z);
            this.addBlock(world, top, x, height, z, box);
            return height;
        }

        this.fillShellDownwards(world, box, style, x, -1, z);

        if (ring == WALL) {
            this.addShell(world, box, style, x, 0, height - 1, z);
            this.addBlock(world, top, x, height, z, box);
            return height;
        }

        this.addBlock(world, style.floor().getDefaultState(), x, 0, z, box);
        this.fill(world, box, x, 1, z, x, CEILING_Y - 1, z);
        this.addShell(world, box, style, x, CEILING_Y, height - 1, z);
        this.addBlock(world, top, x, height, z, box);
        return height;
    }

    private void fillShellDownwards(StructureWorldAccess world, BlockBox box, HutStyle style, int x, int y, int z) {
        BlockPos.Mutable pos = this.offsetPos(x, y, z);

        if (!box.contains(pos)) {
            return;
        }

        while (this.canReplace(world.getBlockState(pos)) && pos.getY() > world.getBottomY() + 1) {
            world.setBlockState(pos, style.shellAt(pos.getY()).getDefaultState(), Block.NOTIFY_LISTENERS);
            pos.move(Direction.DOWN);
        }
    }

    private void addShell(StructureWorldAccess world, BlockBox box, HutStyle style, int x, int minY, int maxY, int z) {
        for (int y = minY; y <= maxY; y++) {
            this.addBlock(world, style.shellAt(this.applyYTransform(y)).getDefaultState(), x, y, z, box);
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
    private Yard sampleYard(StructureWorldAccess world, BlockBox box, HutStyle style) {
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

    private void sampleColumn(StructureWorldAccess world, BlockBox box, Yard yard, int x, int z) {
        BlockPos.Mutable pos = this.offsetPos(x, TOP_Y, z);

        if (!box.contains(pos)) {
            return;
        }

        int lowestY = Math.max(world.getBottomY(), this.offsetPos(x, GROUND_Y - YARD_SCAN_BELOW, z).getY());
        BlockState snow = null;
        while (pos.getY() > lowestY) {
            BlockState state = world.getBlockState(pos);

            if (!state.getFluidState().isEmpty()) {
                return;
            }

            if (state.isOf(Blocks.SNOW)) {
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

    private static boolean isCover(StructureWorldAccess world, BlockPos pos, BlockState state) {
        return state.isReplaceable() || state.isIn(BlockTags.LEAVES) || state.getCollisionShape(world, pos).isEmpty();
    }

    private static Block groundOf(BlockState state) {
        boolean ground = state.isIn(BlockTags.DIRT)
                || state.isIn(BlockTags.SAND)
                || state.isIn(BlockTags.TERRACOTTA)
                || state.isIn(BlockTags.BASE_STONE_OVERWORLD)
                || state.isOf(Blocks.GRAVEL)
                || state.isOf(Blocks.SNOW_BLOCK)
                || state.isOf(Blocks.CLAY)
                || state.isOf(Blocks.PACKED_MUD);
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

    private void buildYard(StructureWorldAccess world, BlockBox box, HutStyle style, Yard yard) {
        for (int x = 0; x < WIDTH; x++) {
            for (int z = 0; z < YARD_DEPTH; z++) {
                this.fill(world, box, x, WALK_Y, z, x, TOP_Y, z);
                this.addBlock(world, yard.tops()[x][z].getDefaultState(), x, GROUND_Y, z, box);
                Block subsoil = yard.subsoils()[x][z];

                if (subsoil == null) {
                    this.fillShellDownwards(world, box, style, x, GROUND_Y - 1, z);
                } else {
                    this.fillDownwards(world, subsoil.getDefaultState(), x, GROUND_Y - 1, z, box);
                }
            }
        }
    }

    private void restoreSnow(StructureWorldAccess world, BlockBox box, Yard yard) {
        for (int x = 0; x < WIDTH; x++) {
            for (int z = 0; z < YARD_DEPTH; z++) {
                BlockState snow = yard.snow()[x][z];
                BlockState ground = this.getBlockAt(world, x, GROUND_Y, z, box);
                boolean free = ground.isOf(yard.tops()[x][z]) && this.getBlockAt(world, x, WALK_Y, z, box).isAir();

                if (snow == null || !free) {
                    continue;
                }

                if (ground.contains(Properties.SNOWY)) {
                    this.addBlock(world, ground.with(Properties.SNOWY, true), x, GROUND_Y, z, box);
                }

                this.addBlock(world, snow, x, WALK_Y, z, box);
            }
        }
    }

    private void lineRoom(StructureWorldAccess world, BlockBox box, HutStyle style) {
        BlockState lining = style.lining().getDefaultState();
        BlockState pillar = withAxis(style.frame().getDefaultState(), Direction.Axis.Y);
        BlockState beam = withAxis(style.frame().getDefaultState(), Direction.Axis.X);
        for (int y = 1; y < CEILING_Y; y++) {
            for (int z = CENTER_Z - ROOM; z <= CENTER_Z + ROOM; z++) {
                this.addBlock(world, lining, CENTER_X - WALL, y, z, box);
                this.addBlock(world, lining, CENTER_X + WALL, y, z, box);
            }

            for (int x : new int[]{CENTER_X - ROOM, CENTER_X + ROOM}) {
                this.addBlock(world, lining, x, y, DOOR_Z, box);
                this.addBlock(world, lining, x, y, BACK_Z, box);
                this.addBlock(world, pillar, x, y, CENTER_Z - ROOM, box);
                this.addBlock(world, pillar, x, y, CENTER_Z + ROOM, box);
            }
        }

        for (int x = CENTER_X - ROOM; x <= CENTER_X + ROOM; x++) {
            for (int z = CENTER_Z - ROOM; z <= CENTER_Z + ROOM; z++) {
                boolean beamRow = Math.abs(z - CENTER_Z) == 1;
                this.addBlock(world, beamRow ? beam : lining, x, CEILING_Y, z, box);
            }
        }
    }

    private void buildFireplace(StructureWorldAccess world, BlockBox box, HutStyle style, Random layout) {
        BlockState hearth = style.hearth().getDefaultState();
        BlockState stairs = style.hearthStairs().getDefaultState();
        for (int x = CENTER_X - 1; x <= CENTER_X + 1; x++) {
            for (int z = BACK_Z; z <= FLUE_Z + 1; z++) {
                boolean solid = z == BACK_Z || (x == CENTER_X && z == FLUE_Z);
                this.fillDownwards(world, hearth, x, -1, z, box);
                this.fillWithOutline(world, box, x, 0, z, x, HEARTH_TOP_Y, z, hearth, hearth, false);
                this.addBlock(world, solid ? hearth : hearthStair(stairs, x, z), x, HEARTH_TOP_Y + 1, z, box);
            }
        }
        this.addBlock(world, hearth, CENTER_X, HEARTH_TOP_Y + 2, FLUE_Z, box);

        this.fill(world, box, CENTER_X, 1, BACK_Z, CENTER_X, 2, BACK_Z);
        this.fill(world, box, CENTER_X, 2, FLUE_Z, CENTER_X, CEILING_Y - 1, FLUE_Z);
        BlockState fire = Blocks.CAMPFIRE.getDefaultState().with(Properties.HORIZONTAL_FACING, Direction.SOUTH);
        this.addBlock(world, fire, CENTER_X, 1, FLUE_Z, box);
        this.buildChimney(world, box, style, fire, layout.nextBoolean() ? 1 : -1);
    }

    private static BlockState hearthStair(BlockState stairs, int x, int z) {
        Direction toFlueX = x < CENTER_X ? Direction.EAST : Direction.WEST;

        if (z == FLUE_Z) {
            return stairs.with(StairsBlock.FACING, toFlueX);
        }

        Direction facing = Direction.SOUTH;
        BlockState stair = stairs.with(StairsBlock.FACING, facing);

        if (x == CENTER_X) {
            return stair;
        }

        StairShape shape = toFlueX == facing.rotateYCounterclockwise() ? StairShape.OUTER_LEFT : StairShape.OUTER_RIGHT;
        return stair.with(StairsBlock.SHAPE, shape);
    }

    private void buildChimney(StructureWorldAccess world, BlockBox box, HutStyle style, BlockState fire, int step) {
        int topX = CENTER_X + step;
        int fireY = STACK_Y + 3;
        Direction toTop = step > 0 ? Direction.EAST : Direction.WEST;
        BlockState wall = style.chimney().getDefaultState().with(WallBlock.UP, true);
        this.addBlock(world, wall, CENTER_X, STACK_Y, FLUE_Z, box);
        this.addBlock(world, withLowSide(wall, toTop), CENTER_X, STACK_Y + 1, FLUE_Z, box);
        this.addBlock(world, withLowSide(wall, toTop.getOpposite()), topX, STACK_Y + 1, FLUE_Z, box);
        this.addBlock(world, wall, topX, STACK_Y + 2, FLUE_Z, box);
        this.addBlock(world, fire, topX, fireY, FLUE_Z, box);

        BlockState trapdoor = style.trapdoor().getDefaultState().with(TrapdoorBlock.OPEN, true);
        this.addBlock(world, trapdoor.with(TrapdoorBlock.FACING, Direction.WEST), topX - 1, fireY, FLUE_Z, box);
        this.addBlock(world, trapdoor.with(TrapdoorBlock.FACING, Direction.EAST), topX + 1, fireY, FLUE_Z, box);
        this.addBlock(world, trapdoor.with(TrapdoorBlock.FACING, Direction.NORTH), topX, fireY, FLUE_Z + 1, box);
        this.addBlock(world, trapdoor.with(TrapdoorBlock.FACING, Direction.SOUTH), topX, fireY, FLUE_Z - 1, box);
    }

    private static BlockState withLowSide(BlockState wall, Direction side) {
        return wall.with(side == Direction.EAST ? WallBlock.EAST_WALL_SHAPE : WallBlock.WEST_WALL_SHAPE, WallShape.LOW);
    }

    private void buildEntrance(StructureWorldAccess world, BlockBox box, Random random, HutStyle style, Random layout) {
        BlockState frame = withAxis(style.frame().getDefaultState(), Direction.Axis.Y);
        this.fill(world, box, CENTER_X, 1, DOOR_Z - 1, CENTER_X, CEILING_Y - 1, DOOR_Z - 1);
        this.fillShellDownwards(world, box, style, CENTER_X, -1, DOOR_Z - 1);
        this.addBlock(world, style.floor().getDefaultState(), CENTER_X, 0, DOOR_Z - 1, box);

        this.fillWithOutline(world, box, CENTER_X - 1, 1, DOOR_Z, CENTER_X - 1, 3, DOOR_Z, frame, frame, false);
        this.fillWithOutline(world, box, CENTER_X + 1, 1, DOOR_Z, CENTER_X + 1, 3, DOOR_Z, frame, frame, false);
        this.addBlock(world, frame, CENTER_X, 3, DOOR_Z, box);
        BlockState door = style.door().getDefaultState().with(DoorBlock.FACING, Direction.SOUTH);
        this.addBlock(world, door.with(DoorBlock.HALF, DoubleBlockHalf.LOWER), CENTER_X, 1, DOOR_Z, box);
        this.addBlock(world, door.with(DoorBlock.HALF, DoubleBlockHalf.UPPER), CENTER_X, 2, DOOR_Z, box);
        this.addBlock(world, style.planks().getDefaultState(), CENTER_X, 0, DOOR_Z, box);
        this.buildPorch(world, box, style);

        if (style.accent() == HutStyle.Accent.PALE_GARDEN) {
            this.buildHangingMoss(world, box);
        }

        for (int z = 0; z < PORCH_Z; z++) {
            this.addBlock(world, pathBlock(style, layout), CENTER_X, GROUND_Y, z, box);
        }
        this.addBlock(world, pathBlock(style, layout), CENTER_X + (layout.nextBoolean() ? 1 : -1), GROUND_Y, 0, box);

        int lightSide = layout.nextBoolean() ? 1 : -1;
        int woodSide = -lightSide;
        BlockState light = layout.nextBoolean() ? Blocks.LANTERN.getDefaultState()
                : Blocks.WALL_TORCH.getDefaultState().with(Properties.HORIZONTAL_FACING, Direction.SOUTH);
        this.addBlock(world, light, CENTER_X + lightSide, CEILING_Y - 1, DOOR_Z - 1, box);

        boolean raisedBed = style.accent() != HutStyle.Accent.SNOW && layout.nextBoolean();

        if (raisedBed && style.accent() == HutStyle.Accent.BADLANDS) {
            BlockState upright = Blocks.BARREL.getDefaultState().with(Properties.FACING, Direction.UP);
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
            BlockState cocoa = Blocks.COCOA.getDefaultState()
                    .with(Properties.HORIZONTAL_FACING, Direction.NORTH)
                    .with(CocoaBlock.AGE, layout.nextInt(CocoaBlock.MAX_AGE + 1));
            this.growPlant(world, box, cocoa, CENTER_X + woodSide, CEILING_Y - 1, DOOR_Z - 1);
        }
    }

    private void buildPorch(StructureWorldAccess world, BlockBox box, HutStyle style) {
        BlockState footing = style.planks().getDefaultState();
        BlockState post = style.fence().getDefaultState();
        BlockState slab = style.slab().getDefaultState().with(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState edge = style.trapdoor()
                .getDefaultState()
                .with(TrapdoorBlock.HALF, BlockHalf.BOTTOM)
                .with(TrapdoorBlock.FACING, Direction.SOUTH);
        for (int x = CENTER_X - 1; x <= CENTER_X + 1; x++) {
            this.fillShellDownwards(world, box, style, x, 0, PORCH_Z);

            if (x == CENTER_X) {
                this.addBlock(world, slab, x, 1, PORCH_Z, box);
            } else {
                this.addBlock(world, footing, x, 1, PORCH_Z, box);
                for (int y = 2; y < CEILING_Y; y++) {
                    this.addBarePost(world, post, x, y, PORCH_Z, box);
                }
            }

            this.addBlock(world, slab, x, CEILING_Y, DOOR_Z - 1, box);
        }

        for (int x = CENTER_X - 2; x <= CENTER_X + 2; x++) {
            this.addBlock(world, edge, x, CEILING_Y, PORCH_Z, box);
        }
    }

    private void buildHangingMoss(StructureWorldAccess world, BlockBox box) {
        BlockState moss = Blocks.PALE_HANGING_MOSS.getDefaultState();
        for (int x : new int[]{CENTER_X - 2, CENTER_X + 2}) {
            this.growPlant(world, box, moss, x, CEILING_Y - 1, PORCH_Z);
        }
    }

    /// Vanilla post-processing connects fences to the mound, so this post is placed bare.
    private void addBarePost(StructureWorldAccess world, BlockState post, int x, int y, int z, BlockBox box) {
        BlockPos pos = this.offsetPos(x, y, z);

        if (box.contains(pos)) {
            world.setBlockState(pos, this.orient(post), Block.NOTIFY_LISTENERS);
        }
    }

    private void buildWoodpile(StructureWorldAccess world, BlockBox box, HutStyle style, int woodSide) {
        int x = CENTER_X + 4 * woodSide;
        BlockState lying = withAxis(style.log().getDefaultState(), Direction.Axis.Z);
        for (int z = 2; z <= 3; z++) {
            this.addBlock(world, lying, x, WALK_Y, z, box);
        }
    }

    private void buildRaisedBed(StructureWorldAccess world, BlockBox box, HutStyle style, int woodSide, Random layout) {
        BlockState trapdoor = style.trapdoor().getDefaultState().with(TrapdoorBlock.OPEN, true);
        Direction out = woodSide > 0 ? Direction.EAST : Direction.WEST;
        BlockState innerBorder = trapdoor.with(TrapdoorBlock.FACING, out.getOpposite());
        BlockState outerBorder = trapdoor.with(TrapdoorBlock.FACING, out);
        int innerX = CENTER_X + 3 * woodSide;
        int outerX = CENTER_X + 4 * woodSide;
        List<Block> crops = style.crops();
        int first = layout.nextInt(crops.size());
        for (int z = 1; z <= 2; z++) {
            int index = z == 1 || crops.size() == 1 ? first : otherIndex(first, crops.size(), layout);
            this.plantBedRow(world, box, crops.get(index), innerX, outerX, z, layout);
            this.addBlock(world, innerBorder, innerX - woodSide, WALK_Y, z, box);
            this.addBlock(world, outerBorder, outerX + woodSide, WALK_Y, z, box);
        }

        for (int x : new int[]{innerX, outerX}) {
            this.addBlock(world, trapdoor.with(TrapdoorBlock.FACING, Direction.SOUTH), x, WALK_Y, 0, box);
            this.addBlock(world, trapdoor.with(TrapdoorBlock.FACING, Direction.NORTH), x, WALK_Y, 3, box);
        }
    }

    private static int otherIndex(int taken, int size, Random layout) {
        return (taken + 1 + layout.nextInt(size - 1)) % size;
    }

    /// A stem row keeps its outer cell empty for the fruit.
    private void plantBedRow(
            StructureWorldAccess world,
            BlockBox box,
            Block crop,
            int innerX,
            int outerX,
            int z,
            Random layout
    ) {
        if (crop instanceof SugarCaneBlock) {
            this.addBlock(world, Blocks.WATER.getDefaultState(), outerX, WALK_Y, z, box);
            this.growPlant(world, box, Blocks.LILY_PAD.getDefaultState(), outerX, WALK_Y + 1, z);
            this.addBlock(world, Blocks.MUD.getDefaultState(), innerX, WALK_Y, z, box);
            int height = layout.nextBetween(1, 2);
            for (int y = 1; y <= height; y++) {
                this.growPlant(world, box, crop.getDefaultState(), innerX, WALK_Y + y, z);
            }
            return;
        }

        if (crop instanceof MushroomPlantBlock) {
            for (int x : new int[]{innerX, outerX}) {
                this.growPlant(world, box, plantState(crop, layout), x, WALK_Y + 1, z);
            }
            return;
        }

        BlockState farmland = Blocks.FARMLAND.getDefaultState()
                .with(FarmlandBlock.MOISTURE, FarmlandBlock.MAX_MOISTURE);
        for (int x : new int[]{innerX, outerX}) {
            this.addBlock(world, farmland, x, WALK_Y, z, box);

            if (x == innerX || !(crop instanceof StemBlock)) {
                this.addBlock(world, cropState(crop, layout), x, WALK_Y + 1, z, box);
            }
        }
    }

    private static BlockState cropState(Block crop, Random layout) {
        if (crop instanceof CropBlock cropBlock) {
            return cropBlock.withAge(layout.nextInt(cropBlock.getMaxAge() + 1));
        }

        BlockState state = crop.getDefaultState();

        if (!state.contains(Properties.AGE_7)) {
            return state;
        }

        return state.with(Properties.AGE_7, layout.nextInt(Properties.AGE_7_MAX + 1));
    }

    private void buildAccent(StructureWorldAccess world, BlockBox box, HutStyle style, Random layout, int woodSide) {
        int outerX = CENTER_X + 3 * woodSide;
        int innerX = CENTER_X + 2 * woodSide;
        int[][] cells = {{outerX, 0}, {innerX, 1}};
        switch (style.accent()) {
            case CACTUS -> this.addBlock(world, Blocks.POTTED_CACTUS.getDefaultState(), outerX, WALK_Y, 0, box);
            case HAY -> this.addBlock(world, Blocks.HAY_BLOCK.getDefaultState(), outerX, WALK_Y, 0, box);
            case SWAMP -> {
                this.growPlant(world, box, plantState(Blocks.RED_MUSHROOM, layout), outerX, WALK_Y, 0);
                this.addBlock(world, Blocks.WATER.getDefaultState(), innerX, GROUND_Y, 1, box);
                this.growPlant(world, box, Blocks.LILY_PAD.getDefaultState(), innerX, WALK_Y, 1);
            }
            case JUNGLE -> {
                this.buildBamboo(world, box, outerX, 0, layout.nextBetween(3, 5));
                this.buildBamboo(world, box, innerX, 1, layout.nextBetween(3, 4));
            }
            case BADLANDS -> {
                int height = layout.nextBetween(1, 2);
                for (int y = 0; y < height; y++) {
                    this.growPlant(world, box, Blocks.CACTUS.getDefaultState(), outerX, WALK_Y + y, 0);
                }
                this.growPlant(world, box, Blocks.DEAD_BUSH.getDefaultState(), innerX, WALK_Y, 1);
            }
            default -> {
                for (int[] cell : cells) {
                    if (style.accent() == HutStyle.Accent.MUSHROOMS) {
                        this.addBlock(world, Blocks.PODZOL.getDefaultState(), cell[0], GROUND_Y, cell[1], box);
                    }

                    this.addBlock(world, accentPlant(style.accent(), layout), cell[0], WALK_Y, cell[1], box);
                }
            }
        }
    }

    private void buildBamboo(StructureWorldAccess world, BlockBox box, int x, int z, int height) {
        BlockState stalk = Blocks.BAMBOO.getDefaultState()
                .with(BambooBlock.AGE, 1)
                .with(BambooBlock.LEAVES, BambooLeaves.NONE)
                .with(BambooBlock.STAGE, 0);
        BlockState leafy = stalk.with(BambooBlock.LEAVES, BambooLeaves.LARGE);
        for (int i = 0; i < height; i++) {
            BlockState piece = switch (height - 1 - i) {
                case 0 -> leafy.with(BambooBlock.STAGE, 1);
                case 1 -> leafy;
                case 2 -> stalk.with(BambooBlock.LEAVES, BambooLeaves.SMALL);
                default -> stalk;
            };

            if (!this.growPlant(world, box, piece, x, WALK_Y + i, z)) {
                return;
            }
        }
    }

    private static BlockState accentPlant(HutStyle.Accent accent, Random layout) {
        return switch (accent) {
            case FERNS -> Blocks.FERN.getDefaultState();
            case MUSHROOMS -> plantState(Blocks.RED_MUSHROOM, layout);
            case PETALS -> plantState(Blocks.PINK_PETALS, layout);
            case SNOW -> Blocks.SNOW.getDefaultState().with(Properties.LAYERS, layout.nextBetween(1, 3));
            case PALE_GARDEN -> Blocks.CLOSED_EYEBLOSSOM.getDefaultState();
            default -> {
                Block[] flowers = {Blocks.POPPY, Blocks.DANDELION, Blocks.CORNFLOWER, Blocks.AZURE_BLUET};
                yield flowers[layout.nextInt(flowers.length)].getDefaultState();
            }
        };
    }

    private static BlockState plantState(Block plant, Random random) {
        if (plant instanceof MushroomPlantBlock) {
            return (random.nextBoolean() ? Blocks.RED_MUSHROOM : Blocks.BROWN_MUSHROOM).getDefaultState();
        }

        BlockState state = plant.getDefaultState();

        if (state.contains(Properties.FLOWER_AMOUNT)) {
            return state
                    .with(Properties.FLOWER_AMOUNT, random.nextBetween(1, 4))
                    .with(Properties.HORIZONTAL_FACING, Direction.Type.HORIZONTAL.random(random));
        }

        return state;
    }

    private static BlockState pathBlock(HutStyle style, Random layout) {
        return (layout.nextInt(3) == 0 ? style.pathAlt() : style.path()).getDefaultState();
    }

    private void buildGrowth(
            StructureWorldAccess world,
            BlockBox box,
            HutStyle style,
            long seed,
            int[][] tops
    ) {
        BlockState leaves = style.leaves().getDefaultState();
        for (int x = 0; x < WIDTH; x++) {
            for (int z = 0; z < DEPTH; z++) {
                int y = tops[x][z] + 1;
                boolean open = tops[x][z] != NO_MOUND && y <= TOP_Y && !keepsClear(x, z);

                if (!open || !this.getBlockAt(world, x, y, z, box).isAir()) {
                    continue;
                }

                Random column = Random.create(columnHash(seed, x, z) ^ GROWTH_MIX);
                int roll = column.nextInt(100);
                boolean leafRoll = roll < LEAVES_CHANCE;
                boolean plantRoll = !leafRoll && roll < LEAVES_CHANCE + PLANT_CHANCE;
                boolean flowerRoll = !leafRoll && !plantRoll && roll < LEAVES_CHANCE + PLANT_CHANCE + FLOWER_CHANCE;

                if (leafRoll && style.leaves() != Blocks.AIR) {
                    this.addBlock(world, leaves.with(LeavesBlock.PERSISTENT, true), x, y, z, box);
                } else if (plantRoll && style.plant() != Blocks.AIR) {
                    this.growPlant(world, box, plantState(style.plant(), column), x, y, z);
                } else if (flowerRoll) {
                    this.growPlant(world, box, biomeFlower(world, box, this.offsetPos(x, y, z), column), x, y, z);
                }
            }
        }
    }

    private static BlockState biomeFlower(StructureWorldAccess world, BlockBox box, BlockPos pos, Random random) {
        BlockState none = Blocks.AIR.getDefaultState();

        if (!box.contains(pos)) {
            return none;
        }

        List<ConfiguredFeature<?, ?>> flowers = world.getBiome(pos).value().getGenerationSettings().getFlowerFeatures();

        if (flowers.isEmpty() || !(flowers.get(0).config() instanceof RandomPatchFeatureConfig patch)) {
            return none;
        }

        if (!(patch.feature().value().feature().value().config() instanceof SimpleBlockFeatureConfig single)) {
            return none;
        }

        BlockState flower = single.toPlace().get(random, pos);
        return flower.contains(Properties.DOUBLE_BLOCK_HALF) ? none : flower;
    }

    private static boolean keepsClear(int x, int z) {
        return Math.abs(x - CENTER_X) <= 2 && (z >= BACK_Z - 1 || z <= DOOR_Z);
    }

    private boolean growPlant(StructureWorldAccess world, BlockBox box, BlockState plant, int x, int y, int z) {
        BlockPos pos = this.offsetPos(x, y, z);

        if (plant.isAir() || !box.contains(pos)) {
            return false;
        }

        if (plant.getBlock() instanceof MushroomPlantBlock) {
            this.addBlock(world, Blocks.PODZOL.getDefaultState(), x, y - 1, z, box);
        }

        if (!this.orient(plant).canPlaceAt(world, pos)) {
            return false;
        }

        this.addBlock(world, plant, x, y, z, box);
        return true;
    }

    private void buildVines(StructureWorldAccess world, BlockBox box, long seed, int[][] tops) {
        for (int x = 0; x < WIDTH; x++) {
            for (int z = 0; z < DEPTH; z++) {
                if (tops[x][z] == NO_MOUND) {
                    continue;
                }

                Random column = Random.create(columnHash(seed, x, z) ^ VINE_MIX);
                for (Direction out : Direction.Type.HORIZONTAL) {
                    // Local +z points north in this piece.
                    int nx = x + out.getOffsetX();
                    int nz = z - out.getOffsetZ();
                    boolean inside = nx >= 0 && nx < WIDTH && nz >= 0 && nz < DEPTH;
                    boolean lower = inside && tops[nx][nz] < tops[x][z];

                    if (column.nextInt(100) >= VINE_CHANCE || !lower || keepsClear(nx, nz)) {
                        continue;
                    }

                    BlockState vine = Blocks.VINE.getDefaultState()
                            .with(VineBlock.getFacingProperty(out.getOpposite()), true);
                    int length = column.nextBetween(1, 2);
                    for (int y = tops[x][z]; y > tops[x][z] - length; y--) {
                        boolean free = this.getBlockAt(world, nx, y, nz, box).isAir();

                        if (!free || !this.growPlant(world, box, vine, nx, y, nz)) {
                            break;
                        }
                    }
                }
            }
        }
    }

    private void buildFurnishing(
            StructureWorldAccess world,
            BlockBox box,
            Random random,
            HutStyle style,
            HermitProfile profile,
            Random layout
    ) {
        BlockState lantern = Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING, true);
        this.addBlock(world, lantern, CENTER_X, CEILING_Y - 1, CENTER_Z, box);

        BlockState carpet = style.carpet().getDefaultState();
        int carpetWidth = layout.nextBetween(2, 3);
        int carpetDepth = layout.nextBetween(2, 3);
        int carpetX = CENTER_X - 1 + layout.nextInt(4 - carpetWidth);
        int carpetZ = CENTER_Z - 1 + layout.nextInt(4 - carpetDepth);
        for (int x = carpetX; x < carpetX + carpetWidth; x++) {
            for (int z = carpetZ; z < carpetZ + carpetDepth; z++) {
                this.addBlock(world, carpet, x, 1, z, box);
            }
        }

        int bedSide = layout.nextBoolean() ? -1 : 1;
        int bedX = CENTER_X + ROOM * bedSide;
        BlockState bed = style.bed().getDefaultState().with(Properties.HORIZONTAL_FACING, Direction.NORTH);
        this.addBlock(world, bed.with(Properties.BED_PART, BedPart.FOOT), bedX, 1, CENTER_Z, box);
        this.addBlock(world, bed.with(Properties.BED_PART, BedPart.HEAD), bedX, 1, CENTER_Z + 1, box);

        List<Slot> slots = freeSlots(bedSide);
        for (int i = slots.size() - 1; i > 0; i--) {
            slots.set(i, slots.set(layout.nextInt(i + 1), slots.get(i)));
        }

        Slot station = slots.get(0);
        BlockState workstation = facingInto(profile.workstation().getDefaultState(), station.into());
        this.addBlock(world, workstation, station.x(), 1, station.z(), box);

        Slot chestSlot = slots.get(1);
        BlockState chest = Blocks.CHEST.getDefaultState().with(Properties.HORIZONTAL_FACING, chestSlot.into());
        BlockPos chestPos = this.offsetPos(chestSlot.x(), 1, chestSlot.z());
        this.addChest(world, box, random, chestPos, LootTables.VILLAGE_PLAINS_CHEST, this.orient(chest));

        Slot barrel = slots.get(2);
        BlockState upright = Blocks.BARREL.getDefaultState().with(Properties.FACING, Direction.UP);
        this.addLootBarrel(world, box, random, upright, barrel.x(), 1, barrel.z());
        this.addBlock(world, style.pottedPlant().getDefaultState(), barrel.x(), 2, barrel.z(), box);

        Slot touch = slots.get(3);
        BlockState candle = Blocks.CANDLE.getDefaultState().with(Properties.LIT, true);
        BlockState touchBlock = facingInto(professionTouch(profile, layout), touch.into());

        if (touchBlock.isOf(Blocks.BARREL)) {
            this.addLootBarrel(world, box, random, touchBlock, touch.x(), 1, touch.z());
        } else {
            this.addBlock(world, touchBlock, touch.x(), 1, touch.z(), box);
        }

        this.addBlock(world, candle, touch.x(), 2, touch.z(), box);
    }

    private void addLootBarrel(
            StructureWorldAccess world,
            BlockBox box,
            Random random,
            BlockState barrel,
            int x,
            int y,
            int z
    ) {
        BlockPos pos = this.offsetPos(x, y, z);
        this.addBlock(world, barrel, x, y, z, box);

        if (box.contains(pos)) {
            LootableInventory.setLootTable(world, random, pos, BARREL_LOOT);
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

    private static BlockState professionTouch(HermitProfile profile, Random layout) {
        if (profile.profession() == VillagerProfession.LIBRARIAN || profile.profession() == VillagerProfession.CLERIC) {
            return Blocks.BOOKSHELF.getDefaultState();
        }

        return (layout.nextBoolean() ? Blocks.BARREL : Blocks.CRAFTING_TABLE).getDefaultState();
    }

    private static BlockState facingInto(BlockState state, Direction into) {
        if (state.contains(Properties.HORIZONTAL_FACING)) {
            state = state.with(Properties.HORIZONTAL_FACING, into);
        }

        if (state.contains(Properties.FACING)) {
            state = state.with(Properties.FACING, into);
        }

        if (state.contains(Properties.BLOCK_FACE)) {
            state = state.with(Properties.BLOCK_FACE, BlockFace.FLOOR);
        }

        return state;
    }

    private static BlockState withAxis(BlockState state, Direction.Axis axis) {
        return state.contains(Properties.AXIS) ? state.with(Properties.AXIS, axis) : state;
    }

    private BlockState orient(BlockState state) {
        return state.mirror(this.getMirror()).rotate(this.getRotation());
    }

    private void spawnHermit(StructureWorldAccess world, BlockBox box, HermitProfile profile) {
        if (this.hermitSpawned || !HermitHutsConfig.get().enabled) {
            return;
        }

        BlockPos pos = this.offsetPos(CENTER_X, 1, CENTER_Z);

        if (!box.contains(pos)) {
            return;
        }

        this.hermitSpawned = true;

        VillagerEntity hermit = EntityType.VILLAGER.create(world.toServerWorld(), SpawnReason.STRUCTURE);

        if (hermit == null) {
            HermitHuts.LOGGER.error("Could not create the hermit villager");
            return;
        }

        hermit.setPersistent();
        hermit.refreshPositionAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.0F, 0.0F);
        hermit.initialize(world, world.getLocalDifficulty(pos), SpawnReason.STRUCTURE, null);
        hermit.setVillagerData(hermit.getVillagerData()
                .withType(world.getRegistryManager(), VillagerType.forBiome(world.getBiome(pos)))
                .withProfession(world.getRegistryManager(), profile.profession())
                .withLevel(1));
        hermit.setCustomName(Text.literal(profile.name()));
        hermit.setCustomNameVisible(HermitHutsConfig.get().nameVisible);
        hermit.addCommandTag(PENDING_TAG);
        hermit.setPositionTarget(this.boundingBox.getCenter(), this.homeRadius());
        world.spawnEntityAndPassengers(hermit);
    }

    /// Horizontal half diagonal of the hut box, rounded up.
    private int homeRadius() {
        return Math.max(1, (int) Math.ceil(Math.hypot(this.boundingBox.getBlockCountX(), this.boundingBox.getBlockCountZ()) / 2.0));
    }
}
