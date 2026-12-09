package com.lion.newtenants.story;

import com.lion.newtenants.site.RoomLighting;
import com.lion.newtenants.site.Site;
import com.lion.newtenants.site.SiteRecord;
import com.lion.newtenants.site.SiteState;
import com.lion.newtenants.site.Variant;
import com.lion.newtenants.tenant.Doorways;
import com.lion.newtenants.tenant.TenantFactory;
import com.lion.newtenants.tenant.TenantNames;
import com.lion.newtenants.tenant.TenantSpots;
import net.minecraft.block.BarrelBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.mob.EvokerEntity;
import net.minecraft.entity.mob.IllagerEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.VindicatorEntity;
import net.minecraft.entity.passive.CatEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.LootTables;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureContext;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructureStart;
import net.minecraft.structure.WoodlandMansionGenerator;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.village.VillagerProfession;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;

final class MansionStory extends BoxStory {
    private static final int TRIES = 128;
    private static final int NEAR_TRIES = 16;
    private static final int MIN_STEWARDS = 4;
    private static final int MAX_STEWARDS = 6;
    private static final int CATS = 3;
    private static final int MIN_VILLAGERS = 5;
    private static final int MAX_VILLAGERS = 8;
    private static final int MIN_LEVEL = 3;
    private static final int MAX_LEVEL = 5;
    private static final int MIN_CHESTS = 1;
    private static final int MAX_CHESTS = 2;
    private static final int CHEST_SPACING = 16;
    private static final int PANTRY_ROOMS = 3;
    private static final int MIN_PANTRY = 1;
    private static final int MAX_PANTRY = 2;
    private static final long STEWARD_SALT = 0x632BE59BD9B4E019L;
    private static final long VILLAGER_SALT = 0x8CB92BA72F3D8DD7L;
    private static final long PANTRY_SALT = 0x510E527FADE682D1L;
    private static final BlockState BARREL = Blocks.BARREL.getDefaultState().with(BarrelBlock.FACING, Direction.UP);
    // Room templates are named by size, wing and number. Stair halls and secret rooms do not match.
    private static final Pattern ROOM = Pattern.compile("\\dx\\d_[a-d]\\d");
    private static final Pattern HALL = Pattern.compile("2x2_\\w+|entrance");
    private static final Pattern SMALL_ROOM = Pattern.compile("1x[12]_[a-z]+\\d");
    // These vanilla templates are the melon and pumpkin farm and the two chest store rooms.
    private static final Set<String> STORE_ROOMS = Set.of("1x2_a8", "1x2_a9", "2x2_a2");
    private static final List<RegistryKey<VillagerProfession>> RESIDENTS = List.of(
            VillagerProfession.LIBRARIAN,
            VillagerProfession.CLERIC,
            VillagerProfession.SHEPHERD,
            VillagerProfession.FARMER
    );

    @Override
    public String id() {
        return "mansion";
    }

    @Override
    public boolean lightsByRoom() {
        return true;
    }

    @Override
    public List<RoomLighting> roomLighting(Site site) {
        List<StructurePiece> pieces = site.start().getChildren();
        List<String> templates = templates(site);
        int ground = pieces.stream()
                .mapToInt(piece -> piece.getBoundingBox().getMinY())
                .min()
                .orElse(0);
        List<RoomLighting> lighting = new ArrayList<>();
        for (int i = 0; i < pieces.size(); i++) {
            boolean upper = pieces.get(i).getBoundingBox().getMinY() > ground;
            lighting.add(lighting(templates.get(i), upper));
        }
        return lighting;
    }

    private static RoomLighting lighting(String template, boolean upper) {
        if (!upper) {
            return RoomLighting.WALL_ONLY;
        }

        if (HALL.matcher(template).matches()) {
            return RoomLighting.CHANDELIER;
        }

        return SMALL_ROOM.matcher(template).matches() ? RoomLighting.HANGING : RoomLighting.WALL_ONLY;
    }

    @Override
    @Nullable
    public BlockBox focus(ServerWorld world, StructureStart start, Variant variant) {
        return StructurePieces.largest(start);
    }

    @Override
    public int hostileCastSize(Site site) {
        return 1 + rollCount(site, STEWARD_SALT, MIN_STEWARDS, MAX_STEWARDS);
    }

    @Override
    public List<MobEntity> spawnHostile(Site site, SiteRecord record) {
        List<MobEntity> tenants = new ArrayList<>();
        EvokerEntity lord = TenantFactory.create(
                site,
                EntityType.EVOKER,
                spot(site),
                Text.translatableWithFallback("new_tenants.name.lord", "Lord %s", site.name())
        );

        if (lord == null) {
            return tenants;
        }

        TenantFactory.spawnInto(tenants, site, lord);
        spawnStewards(tenants, site, hostileCastSize(site) - 1);
        return tenants;
    }

    @Override
    public List<MobEntity> spawnMissing(Site site, SiteRecord record, int missing) {
        List<MobEntity> tenants = new ArrayList<>();
        spawnStewards(tenants, site, missing);
        return tenants;
    }

    @Override
    public List<MobEntity> spawnFriendly(Site site, SiteRecord record) {
        List<MobEntity> tenants = new ArrayList<>();
        BlockPos first = spot(site);

        if (first == null) {
            return tenants;
        }

        for (int i = 0; i < CATS; i++) {
            BlockPos spot = i == 0 ? first : TenantSpots.near(site.world(), first, NEAR_TRIES, pos -> true);
            CatEntity cat = TenantFactory.create(
                    site,
                    EntityType.CAT,
                    spot,
                    Text.literal(TenantNames.pickPet(site.key(), i))
            );

            if (cat == null) {
                continue;
            }

            site.world().getRegistryManager().getOrThrow(RegistryKeys.CAT_VARIANT).getRandom(site.world().getRandom())
                    .ifPresent(entry -> cat.setComponent(DataComponentTypes.CAT_VARIANT, entry));
            TenantFactory.spawnInto(tenants, site, cat);
        }

        if (tenants.isEmpty()) {
            return tenants;
        }

        List<BlockPos> spots = TenantSpots.spread(
                site.world(),
                StructurePieces.boxes(site.start()),
                rollCount(site, VILLAGER_SALT, MIN_VILLAGERS, MAX_VILLAGERS),
                PIECE_TRIES,
                indoors(site)
        );
        spawnResidents(tenants, site, spots, RESIDENTS, CATS, MIN_LEVEL, MAX_LEVEL);
        discardIllagers(site);
        return tenants;
    }

    /// Vanilla spawns the house illagers with each new chunk of the mansion.
    @Override
    public void maintainFriendly(Site site, SiteRecord record, SiteState state) {
        discardIllagers(site);
        List<Integer> pending = StrongholdHousing.pending(site, record);

        if (pending.isEmpty()) {
            return;
        }

        furnishPieces(site, record, pending, templates(site));
        state.markDirty();
    }

    /// The pieces come first, so the beds see the final blocks.
    @Override
    public void furnish(Site site, SiteRecord record) {
        if (record.variant != Variant.FRIENDLY) {
            return;
        }

        boolean firstMoveIn = record.furnishedPieces.isEmpty();
        List<String> templates = templates(site);
        furnishPieces(site, record, StrongholdHousing.pending(site, record), templates);

        if (!record.lootChests) {
            record.lootChests = true;
            placeLootChests(site, record);
        }

        if (record.beds.isEmpty()) {
            Dormitory.furnish(site, record, Blocks.WHITE_BED, null, Set.of());
        }

        if (firstMoveIn) {
            JobBlocks.place(site, record, rooms(site, templates));
        }
    }

    private static void furnishPieces(Site site, SiteRecord record, List<Integer> pending, List<String> templates) {
        List<StructurePiece> pieces = site.start().getChildren();
        int bell = StructurePieces.largestIndex(site.start(), index -> ROOM.matcher(templates.get(index)).matches());
        List<Integer> stores = storeRooms(templates);
        for (int index : pending) {
            StructurePiece piece = pieces.get(index);
            BlockBox box = piece.getBoundingBox();

            if (piece instanceof WoodlandMansionGenerator.Piece mansionPiece) {
                MansionFace.recolor(site.world(), record, mansionPiece, templates.get(index));
            }

            Inhabited.clearRemoved(site, record, box);

            if (index == bell) {
                Inhabited.placeBell(site, record, box);
            }

            if (stores.contains(index)) {
                stockPantry(site, record, box, index);
            }

            record.furnishedPieces.add(index);
        }
    }

    private static List<String> templates(Site site) {
        StructureContext context = StructureContext.from(site.world());
        return site.start().getChildren()
                .stream()
                .map(piece -> piece instanceof WoodlandMansionGenerator.Piece
                        ? piece.toNbt(context).getString("Template", "")
                        : "")
                .toList();
    }

    private static List<BlockBox> rooms(Site site, List<String> templates) {
        List<StructurePiece> pieces = site.start().getChildren();
        List<BlockBox> rooms = new ArrayList<>();
        for (int i = 0; i < pieces.size(); i++) {
            if (ROOM.matcher(templates.get(i)).matches()) {
                rooms.add(pieces.get(i).getBoundingBox());
            }
        }
        return rooms;
    }

    private static List<Integer> storeRooms(List<String> templates) {
        List<Integer> stores = new ArrayList<>();
        for (int i = 0; i < templates.size() && stores.size() < PANTRY_ROOMS; i++) {
            if (STORE_ROOMS.contains(templates.get(i))) {
                stores.add(i);
            }
        }
        return stores;
    }

    /// A spot with a mob on it stays free, so no container traps the mob.
    private static void stockPantry(Site site, SiteRecord record, BlockBox box, int index) {
        ServerWorld world = site.world();
        Random random = site.random(PANTRY_SALT ^ index);
        List<Inhabited.WallSpot> spots = Util.copyShuffled(Inhabited.wallSpots(site, record, box).stream(), random);
        int wanted = random.nextBetween(MIN_PANTRY, MAX_PANTRY);
        int placed = 0;
        for (Inhabited.WallSpot spot : spots) {
            if (placed >= wanted) {
                break;
            }

            BlockPos pos = spot.pos();

            if (!world.getOtherEntities(null, new Box(pos)).isEmpty()) {
                continue;
            }

            BlockState container = random.nextBoolean() ? BARREL : Inhabited.chestAgainstWall(world, pos);

            if (Inhabited.placeContainer(site, record, pos, container, Inhabited.PANTRY)) {
                placed++;
            }
        }
    }

    private static void placeLootChests(Site site, SiteRecord record) {
        ServerWorld world = site.world();
        Random random = world.getRandom();
        Set<BlockPos> corners = new LinkedHashSet<>();
        for (BlockBox box : StructurePieces.boxes(site.start())) {
            corners.addAll(TenantSpots.corners(world, box));
        }

        List<BlockPos> order = Util.copyShuffled(corners.stream(), random);
        int wanted = random.nextBetween(MIN_CHESTS, MAX_CHESTS);
        List<BlockPos> placed = new ArrayList<>();
        for (BlockPos pos : order) {
            if (placed.size() >= wanted) {
                break;
            }

            boolean crowded = placed.stream()
                    .anyMatch(chest -> chest.isWithinDistance(pos, CHEST_SPACING));
            BlockState chest = Inhabited.chestAgainstWall(world, pos);

            if (crowded || Doorways.isNearPassage(world, pos)) {
                continue;
            }

            if (Inhabited.placeContainer(site, record, pos, chest, LootTables.WOODLAND_MANSION_CHEST)) {
                placed.add(pos);
            }
        }
    }

    private static void discardIllagers(Site site) {
        site.world()
                .getEntitiesByClass(
                        IllagerEntity.class,
                        Box.from(site.bounds()),
                        illager -> illager.isPersistent()
                                && !illager.hasCustomName()
                                && !illager.getCommandTags().contains(TenantFactory.TAG)
                )
                .forEach(Entity::discard);
    }

    private void spawnStewards(List<MobEntity> tenants, Site site, int count) {
        List<BlockPos> spots = TenantSpots.spread(
                site.world(),
                StructurePieces.boxes(site.start()),
                count,
                PIECE_TRIES,
                indoors(site)
        );
        for (BlockPos spot : spots) {
            VindicatorEntity steward = TenantFactory.create(
                    site,
                    EntityType.VINDICATOR,
                    spot,
                    Text.translatableWithFallback("new_tenants.name.steward", "Steward")
            );

            if (steward == null) {
                continue;
            }

            steward.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
            TenantFactory.spawnInto(tenants, site, steward);
        }
    }

    private static Predicate<BlockPos> indoors(Site site) {
        return pos -> TenantSpots.isRoofed(site.world(), pos);
    }

    /// A fence or wall below a spot pushes into the mob box, so the leader needs a full floor.
    @Nullable
    private static BlockPos spot(Site site) {
        ServerWorld world = site.world();
        Predicate<BlockPos> fullFloor = pos -> {
            BlockPos floor = pos.down();
            return world.getBlockState(floor).isSideSolidFullSquare(world, floor, Direction.UP);
        };
        BlockPos spot = TenantSpots.inside(world, site.box(), TRIES, fullFloor);

        if (spot != null) {
            return spot;
        }

        List<BlockPos> any = TenantSpots.spread(
                world,
                StructurePieces.boxes(site.start()),
                1,
                PIECE_TRIES,
                indoors(site).and(fullFloor)
        );
        return any.isEmpty() ? null : any.get(0);
    }
}
