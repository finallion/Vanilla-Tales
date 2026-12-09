package com.lion.newtenants.story;

import com.lion.newtenants.site.Site;
import com.lion.newtenants.site.SiteRecord;
import com.lion.newtenants.site.SiteState;
import com.lion.newtenants.site.Variant;
import com.lion.newtenants.tenant.TenantFactory;
import com.lion.newtenants.tenant.TenantSpots;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndPortalFrameBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

final class StrongholdStory extends BoxStory {
    private static final int TRIES = 96;
    private static final int MIN_GARRISON = 6;
    private static final int MAX_GARRISON = 10;
    private static final int MIN_VILLAGERS = 5;
    private static final int MAX_VILLAGERS = 8;
    private static final int MIN_LEVEL = 3;
    private static final int MAX_LEVEL = 5;
    private static final int LIBRARIAN_LEVEL = 5;
    private static final int FRAME_COUNT = 12;
    private static final long GARRISON_SALT = 0x5DEECE66DL;
    private static final long VILLAGER_SALT = 0x2545F4914F6CDD1DL;
    private static final List<ResourceKey<VillagerProfession>> RESIDENTS = List.of(
            VillagerProfession.LIBRARIAN,
            VillagerProfession.CLERIC,
            VillagerProfession.CARTOGRAPHER,
            VillagerProfession.MASON
    );

    @Override
    public String id() {
        return "stronghold";
    }

    @Override
    public Variant adjustVariant(ServerLevel world, StructureStart start, Variant rolled) {
        return StructurePieces.firstOf(start, StructurePieceType.STRONGHOLD_LIBRARY) == null ? Variant.HOSTILE : rolled;
    }

    @Override
    @Nullable
    public BoundingBox focus(ServerLevel world, StructureStart start, Variant variant) {
        return StructurePieces.firstOf(
                start,
                variant == Variant.FRIENDLY ? StructurePieceType.STRONGHOLD_LIBRARY
                : StructurePieceType.STRONGHOLD_PORTAL_ROOM
        );
    }

    @Override
    public boolean isResolvedExternally(Site site) {
        BoundingBox room = StructurePieces.firstOf(site.start(), StructurePieceType.STRONGHOLD_PORTAL_ROOM);

        if (room == null) {
            return false;
        }

        int eyes = 0;
        for (BlockPos pos : (Iterable<BlockPos>) BlockPos.betweenClosedStream(room)::iterator) {
            BlockState state = site.world().getBlockState(pos);

            if (state.is(Blocks.END_PORTAL_FRAME) && state.getValue(EndPortalFrameBlock.HAS_EYE)) {
                eyes++;
            }
        }
        return eyes >= FRAME_COUNT;
    }

    @Override
    public int hostileCastSize(Site site) {
        return rollCount(site, GARRISON_SALT, MIN_GARRISON, MAX_GARRISON);
    }

    @Override
    public List<Mob> spawnHostile(Site site, SiteRecord record) {
        List<Mob> tenants = new ArrayList<>();
        Zombie castellan = soldier(
                site,
                garrisonSpot(site),
                Component.translatableWithFallback("new_tenants.name.castellan", "Castellan %s", site.name()),
                true
        );

        if (castellan == null) {
            return tenants;
        }

        TenantFactory.spawnInto(tenants, site, castellan);
        spawnSoldiers(tenants, site, hostileCastSize(site) - 1);
        return tenants;
    }

    @Override
    public List<Mob> spawnMissing(Site site, SiteRecord record, int missing) {
        List<Mob> tenants = new ArrayList<>();
        spawnSoldiers(tenants, site, missing);
        return tenants;
    }

    @Override
    public List<Mob> spawnFriendly(Site site, SiteRecord record) {
        List<Mob> tenants = new ArrayList<>();
        TenantFactory.spawnInto(
                tenants,
                site,
                TenantFactory.createVillager(
                        site,
                        TenantSpots.inside(site.world(), site.box(), TRIES, openAir(site.world())),
                        VillagerProfession.LIBRARIAN,
                        LIBRARIAN_LEVEL,
                        Component.literal(site.name())
                )
        );

        if (tenants.isEmpty()) {
            return tenants;
        }

        List<BlockPos> spots = TenantSpots.spread(
                site.world(),
                StructurePieces.boxes(site.start()),
                rollCount(site, VILLAGER_SALT, MIN_VILLAGERS, MAX_VILLAGERS) - 1,
                PIECE_TRIES,
                openAir(site.world())
        );
        spawnResidents(tenants, site, spots, RESIDENTS, 1, MIN_LEVEL, MAX_LEVEL);
        return tenants;
    }

    @Override
    public Block lanternPost() {
        return StrongholdHousing.FENCE;
    }

    @Override
    public void furnish(Site site, SiteRecord record) {
        if (record.variant != Variant.FRIENDLY) {
            return;
        }

        boolean firstMoveIn = record.furnishedPieces.isEmpty();
        List<Integer> pieces = StrongholdHousing.pending(site, record);
        StrongholdHousing.strip(site, record, pieces);

        if (record.beds.isEmpty()) {
            StrongholdHousing.furnishBeds(site, record);
        }

        StrongholdHousing.decorate(site, record, pieces);

        if (firstMoveIn) {
            JobBlocks.place(
                    site,
                    record,
                    StrongholdHousing.jobRooms(site, record),
                    StrongholdHousing.spareJobRooms(site, record)
            );
        }
    }

    @Override
    public void maintainFriendly(Site site, SiteRecord record, SiteState state) {
        List<Integer> pieces = StrongholdHousing.pending(site, record);

        if (pieces.isEmpty()) {
            return;
        }

        StrongholdHousing.strip(site, record, pieces);
        StrongholdHousing.decorate(site, record, pieces);
        state.setDirty();
    }

    @Nullable
    private static BlockPos garrisonSpot(Site site) {
        return TenantSpots.inside(site.world(), site.box(), TRIES, garrisonFloor(site.world()));
    }

    @Nullable
    private static Zombie soldier(Site site, @Nullable BlockPos spot, @Nullable Component name, boolean leader) {
        Zombie zombie = TenantFactory.create(site, EntityTypes.ZOMBIE, spot, name);

        if (zombie == null) {
            return null;
        }

        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        zombie.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        zombie.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
        zombie.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));

        if (leader) {
            zombie.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        }

        return zombie;
    }

    private static void spawnSoldiers(List<Mob> tenants, Site site, int count) {
        List<BlockPos> spots = TenantSpots.spread(
                site.world(),
                StructurePieces.boxes(site.start()),
                count,
                PIECE_TRIES,
                garrisonFloor(site.world())
        );
        Component name = Component.translatableWithFallback("new_tenants.name.stronghold_guardian", "Stronghold Guardian");
        for (BlockPos spot : spots) {
            TenantFactory.spawnInto(tenants, site, soldier(site, spot, name, false));
        }
    }

    private static boolean isOpenAir(ServerLevel world, BlockPos pos) {
        return world.getBlockState(pos).isAir() && world.getBlockState(pos.above()).isAir()
                && !world.getBlockState(pos.below()).is(Blocks.END_PORTAL_FRAME);
    }

    private static Predicate<BlockPos> openAir(ServerLevel world) {
        return pos -> isOpenAir(world, pos);
    }

    private static Predicate<BlockPos> garrisonFloor(ServerLevel world) {
        return pos -> isOpenAir(world, pos) && world.getBlockState(pos.below()).is(Inhabited.GARRISON_FLOOR);
    }
}
