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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.monster.illager.AbstractIllager;
import net.minecraft.world.entity.monster.illager.Evoker;
import net.minecraft.world.entity.monster.illager.Vindicator;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.structures.WoodlandMansionPieces;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.AABB;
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
    private static final BlockState BARREL = Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP);
    // Room templates are named by size, wing and number. Stair halls and secret rooms do not match.
    private static final Pattern ROOM = Pattern.compile("\\dx\\d_[a-d]\\d");
    private static final Pattern HALL = Pattern.compile("2x2_\\w+|entrance");
    private static final Pattern SMALL_ROOM = Pattern.compile("1x[12]_[a-z]+\\d");
    // These vanilla templates are the melon and pumpkin farm and the two chest store rooms.
    private static final Set<String> STORE_ROOMS = Set.of("1x2_a8", "1x2_a9", "2x2_a2");
    private static final List<ResourceKey<VillagerProfession>> RESIDENTS = List.of(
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
        List<StructurePiece> pieces = site.start().getPieces();
        List<String> templates = templates(site);
        int ground = pieces.stream()
                .mapToInt(piece -> piece.getBoundingBox().minY())
                .min()
                .orElse(0);
        List<RoomLighting> lighting = new ArrayList<>();
        for (int i = 0; i < pieces.size(); i++) {
            boolean upper = pieces.get(i).getBoundingBox().minY() > ground;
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
    public BoundingBox focus(ServerLevel world, StructureStart start, Variant variant) {
        return StructurePieces.largest(start);
    }

    @Override
    public int hostileCastSize(Site site) {
        return 1 + rollCount(site, STEWARD_SALT, MIN_STEWARDS, MAX_STEWARDS);
    }

    @Override
    public List<Mob> spawnHostile(Site site, SiteRecord record) {
        List<Mob> tenants = new ArrayList<>();
        Evoker lord = TenantFactory.create(
                site,
                EntityTypes.EVOKER,
                spot(site),
                Component.translatableWithFallback("new_tenants.name.lord", "Lord %s", site.name())
        );

        if (lord == null) {
            return tenants;
        }

        TenantFactory.spawnInto(tenants, site, lord);
        spawnStewards(tenants, site, hostileCastSize(site) - 1);
        return tenants;
    }

    @Override
    public List<Mob> spawnMissing(Site site, SiteRecord record, int missing) {
        List<Mob> tenants = new ArrayList<>();
        spawnStewards(tenants, site, missing);
        return tenants;
    }

    @Override
    public List<Mob> spawnFriendly(Site site, SiteRecord record) {
        List<Mob> tenants = new ArrayList<>();
        BlockPos first = spot(site);

        if (first == null) {
            return tenants;
        }

        for (int i = 0; i < CATS; i++) {
            BlockPos spot = i == 0 ? first : TenantSpots.near(site.world(), first, NEAR_TRIES, pos -> true);
            Cat cat = TenantFactory.create(
                    site,
                    EntityTypes.CAT,
                    spot,
                    Component.literal(TenantNames.pickPet(site.key(), i))
            );

            if (cat == null) {
                continue;
            }

            site.world().registryAccess().lookupOrThrow(Registries.CAT_VARIANT).getRandom(site.world().getRandom())
                    .ifPresent(entry -> cat.setComponent(DataComponents.CAT_VARIANT, entry));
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
        state.setDirty();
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
            Dormitory.furnish(site, record, Blocks.BED.white(), null, Set.of());
        }

        if (firstMoveIn) {
            JobBlocks.place(site, record, rooms(site, templates));
        }
    }

    private static void furnishPieces(Site site, SiteRecord record, List<Integer> pending, List<String> templates) {
        List<StructurePiece> pieces = site.start().getPieces();
        int bell = StructurePieces.largestIndex(site.start(), index -> ROOM.matcher(templates.get(index)).matches());
        List<Integer> stores = storeRooms(templates);
        for (int index : pending) {
            StructurePiece piece = pieces.get(index);
            BoundingBox box = piece.getBoundingBox();

            if (piece instanceof WoodlandMansionPieces.WoodlandMansionPiece mansionPiece) {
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
        StructurePieceSerializationContext context = StructurePieceSerializationContext.fromLevel(site.world());
        return site.start().getPieces()
                .stream()
                .map(piece -> piece instanceof WoodlandMansionPieces.WoodlandMansionPiece
                        ? piece.createTag(context).getStringOr("Template", "")
                        : "")
                .toList();
    }

    private static List<BoundingBox> rooms(Site site, List<String> templates) {
        List<StructurePiece> pieces = site.start().getPieces();
        List<BoundingBox> rooms = new ArrayList<>();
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
    private static void stockPantry(Site site, SiteRecord record, BoundingBox box, int index) {
        ServerLevel world = site.world();
        RandomSource random = site.random(PANTRY_SALT ^ index);
        List<Inhabited.WallSpot> spots = Util.toShuffledList(Inhabited.wallSpots(site, record, box).stream(), random);
        int wanted = random.nextIntBetweenInclusive(MIN_PANTRY, MAX_PANTRY);
        int placed = 0;
        for (Inhabited.WallSpot spot : spots) {
            if (placed >= wanted) {
                break;
            }

            BlockPos pos = spot.pos();

            if (!world.getEntities(null, new AABB(pos)).isEmpty()) {
                continue;
            }

            BlockState container = random.nextBoolean() ? BARREL : Inhabited.chestAgainstWall(world, pos);

            if (Inhabited.placeContainer(site, record, pos, container, Inhabited.PANTRY)) {
                placed++;
            }
        }
    }

    private static void placeLootChests(Site site, SiteRecord record) {
        ServerLevel world = site.world();
        RandomSource random = world.getRandom();
        Set<BlockPos> corners = new LinkedHashSet<>();
        for (BoundingBox box : StructurePieces.boxes(site.start())) {
            corners.addAll(TenantSpots.corners(world, box));
        }

        List<BlockPos> order = Util.toShuffledList(corners.stream(), random);
        int wanted = random.nextIntBetweenInclusive(MIN_CHESTS, MAX_CHESTS);
        List<BlockPos> placed = new ArrayList<>();
        for (BlockPos pos : order) {
            if (placed.size() >= wanted) {
                break;
            }

            boolean crowded = placed.stream()
                    .anyMatch(chest -> chest.closerThan(pos, CHEST_SPACING));
            BlockState chest = Inhabited.chestAgainstWall(world, pos);

            if (crowded || Doorways.isNearPassage(world, pos)) {
                continue;
            }

            if (Inhabited.placeContainer(site, record, pos, chest, BuiltInLootTables.WOODLAND_MANSION)) {
                placed.add(pos);
            }
        }
    }

    private static void discardIllagers(Site site) {
        site.world()
                .getEntitiesOfClass(
                        AbstractIllager.class,
                        AABB.of(site.bounds()),
                        illager -> illager.isPersistenceRequired()
                                && !illager.hasCustomName()
                                && !illager.entityTags().contains(TenantFactory.TAG)
                )
                .forEach(Entity::discard);
    }

    private void spawnStewards(List<Mob> tenants, Site site, int count) {
        List<BlockPos> spots = TenantSpots.spread(
                site.world(),
                StructurePieces.boxes(site.start()),
                count,
                PIECE_TRIES,
                indoors(site)
        );
        for (BlockPos spot : spots) {
            Vindicator steward = TenantFactory.create(
                    site,
                    EntityTypes.VINDICATOR,
                    spot,
                    Component.translatableWithFallback("new_tenants.name.steward", "Steward")
            );

            if (steward == null) {
                continue;
            }

            steward.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
            TenantFactory.spawnInto(tenants, site, steward);
        }
    }

    private static Predicate<BlockPos> indoors(Site site) {
        return pos -> TenantSpots.isRoofed(site.world(), pos);
    }

    /// A fence or wall below a spot pushes into the mob box, so the leader needs a full floor.
    @Nullable
    private static BlockPos spot(Site site) {
        ServerLevel world = site.world();
        Predicate<BlockPos> fullFloor = pos -> {
            BlockPos floor = pos.below();
            return world.getBlockState(floor).isFaceSturdy(world, floor, Direction.UP);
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
