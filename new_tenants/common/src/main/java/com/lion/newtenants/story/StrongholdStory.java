package com.lion.newtenants.story;

import com.lion.newtenants.site.Site;
import com.lion.newtenants.site.SiteRecord;
import com.lion.newtenants.site.SiteState;
import com.lion.newtenants.site.Variant;
import com.lion.newtenants.tenant.TenantFactory;
import com.lion.newtenants.tenant.TenantSpots;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.EndPortalFrameBlock;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructurePieceType;
import net.minecraft.structure.StructureStart;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.registry.RegistryKey;
import net.minecraft.village.VillagerProfession;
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
    private static final List<RegistryKey<VillagerProfession>> RESIDENTS = List.of(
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
    public Variant adjustVariant(ServerWorld world, StructureStart start, Variant rolled) {
        return StructurePieces.firstOf(start, StructurePieceType.STRONGHOLD_LIBRARY) == null ? Variant.HOSTILE : rolled;
    }

    @Override
    @Nullable
    public BlockBox focus(ServerWorld world, StructureStart start, Variant variant) {
        return StructurePieces.firstOf(
                start,
                variant == Variant.FRIENDLY ? StructurePieceType.STRONGHOLD_LIBRARY
                : StructurePieceType.STRONGHOLD_PORTAL_ROOM
        );
    }

    @Override
    public boolean isResolvedExternally(Site site) {
        BlockBox room = StructurePieces.firstOf(site.start(), StructurePieceType.STRONGHOLD_PORTAL_ROOM);

        if (room == null) {
            return false;
        }

        int eyes = 0;
        for (BlockPos pos : (Iterable<BlockPos>) BlockPos.stream(room)::iterator) {
            BlockState state = site.world().getBlockState(pos);

            if (state.isOf(Blocks.END_PORTAL_FRAME) && state.get(EndPortalFrameBlock.EYE)) {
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
    public List<MobEntity> spawnHostile(Site site, SiteRecord record) {
        List<MobEntity> tenants = new ArrayList<>();
        ZombieEntity castellan = soldier(
                site,
                garrisonSpot(site),
                Text.translatableWithFallback("new_tenants.name.castellan", "Castellan %s", site.name()),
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
    public List<MobEntity> spawnMissing(Site site, SiteRecord record, int missing) {
        List<MobEntity> tenants = new ArrayList<>();
        spawnSoldiers(tenants, site, missing);
        return tenants;
    }

    @Override
    public List<MobEntity> spawnFriendly(Site site, SiteRecord record) {
        List<MobEntity> tenants = new ArrayList<>();
        TenantFactory.spawnInto(
                tenants,
                site,
                TenantFactory.createVillager(
                        site,
                        TenantSpots.inside(site.world(), site.box(), TRIES, openAir(site.world())),
                        VillagerProfession.LIBRARIAN,
                        LIBRARIAN_LEVEL,
                        Text.literal(site.name())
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
        state.markDirty();
    }

    @Nullable
    private static BlockPos garrisonSpot(Site site) {
        return TenantSpots.inside(site.world(), site.box(), TRIES, garrisonFloor(site.world()));
    }

    @Nullable
    private static ZombieEntity soldier(Site site, @Nullable BlockPos spot, @Nullable Text name, boolean leader) {
        ZombieEntity zombie = TenantFactory.create(site, EntityType.ZOMBIE, spot, name);

        if (zombie == null) {
            return null;
        }

        zombie.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        zombie.equipStack(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        zombie.equipStack(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
        zombie.equipStack(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));

        if (leader) {
            zombie.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        }

        return zombie;
    }

    private static void spawnSoldiers(List<MobEntity> tenants, Site site, int count) {
        List<BlockPos> spots = TenantSpots.spread(
                site.world(),
                StructurePieces.boxes(site.start()),
                count,
                PIECE_TRIES,
                garrisonFloor(site.world())
        );
        Text name = Text.translatableWithFallback("new_tenants.name.stronghold_guardian", "Stronghold Guardian");
        for (BlockPos spot : spots) {
            TenantFactory.spawnInto(tenants, site, soldier(site, spot, name, false));
        }
    }

    private static boolean isOpenAir(ServerWorld world, BlockPos pos) {
        return world.getBlockState(pos).isAir() && world.getBlockState(pos.up()).isAir()
                && !world.getBlockState(pos.down()).isOf(Blocks.END_PORTAL_FRAME);
    }

    private static Predicate<BlockPos> openAir(ServerWorld world) {
        return pos -> isOpenAir(world, pos);
    }

    private static Predicate<BlockPos> garrisonFloor(ServerWorld world) {
        return pos -> isOpenAir(world, pos) && world.getBlockState(pos.down()).isIn(Inhabited.GARRISON_FLOOR);
    }
}
