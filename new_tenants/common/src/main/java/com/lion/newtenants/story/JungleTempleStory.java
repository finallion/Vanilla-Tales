package com.lion.newtenants.story;

import com.lion.newtenants.site.Site;
import com.lion.newtenants.site.SiteRecord;
import com.lion.newtenants.tenant.TenantFactory;
import com.lion.newtenants.tenant.TenantSpots;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

final class JungleTempleStory implements TenantStory {
    private static final int LEAF_GREEN = 0x3F6B2A;
    private static final int TRIES = 5;
    private static final int INSIDE_TRIES = 120;
    private static final int NEAR_TRIES = 16;
    private static final int WALL_INSET = 2;
    /// Vanilla builds the lowest floor below the piece box, from local y -4.
    private static final int BASEMENT_DEPTH = 4;
    private static final int GUARDS = 2;
    private static final int PARROTS = 2;

    @Override
    public String id() {
        return "jungle_pyramid";
    }

    @Override
    public int lightCount() {
        return 6;
    }

    @Override
    public BoundingBox spotBox(Site site) {
        BoundingBox box = site.box();
        return new BoundingBox(
                box.minX() + WALL_INSET,
                box.minY() - BASEMENT_DEPTH,
                box.minZ() + WALL_INSET,
                box.maxX() - WALL_INSET,
                box.maxY(),
                box.maxZ() - WALL_INSET
        );
    }

    @Override
    public int hostileCastSize(Site site) {
        return 1 + GUARDS;
    }

    @Override
    public List<Mob> spawnHostile(Site site, SiteRecord record) {
        List<Mob> tenants = new ArrayList<>();
        BlockPos spot = leaderSpot(site);
        Skeleton keeper = skeleton(
                site,
                spot,
                Component.translatableWithFallback("new_tenants.name.keeper", "Keeper %s", site.name()),
                true
        );

        if (keeper == null) {
            return tenants;
        }

        TenantFactory.spawnInto(tenants, site, keeper);
        spawnGuards(tenants, site, spot, GUARDS);

        if (record.companions.isEmpty()) {
            spawnParrots(site, record, spot, PARROTS);
        }

        return tenants;
    }

    @Override
    public List<Mob> spawnMissing(Site site, SiteRecord record, int missing) {
        List<Mob> tenants = new ArrayList<>();
        BlockPos center = TenantFactory.leaderPos(site, record);

        if (center == null) {
            center = leaderSpot(site);
        }

        if (center == null) {
            return tenants;
        }

        spawnGuards(tenants, site, center, missing);
        return tenants;
    }

    @Override
    public List<Mob> spawnFriendly(Site site, SiteRecord record) {
        List<Mob> tenants = new ArrayList<>();
        BlockPos spot = leaderSpot(site);

        if (spot == null) {
            return tenants;
        }

        TenantFactory.spawnInto(
                tenants,
                site,
                TenantFactory.createVillager(site, spot, VillagerProfession.CARTOGRAPHER, 3, Component.literal(site.name()))
        );

        if (!tenants.isEmpty()) {
            spawnParrots(site, record, spot, 1);
        }

        return tenants;
    }

    @Nullable
    private BlockPos leaderSpot(Site site) {
        return TenantSpots.inside(
                site.world(),
                spotBox(site),
                INSIDE_TRIES,
                pos -> TenantSpots.isRoofed(site.world(), pos)
        );
    }

    @Nullable
    private Skeleton skeleton(Site site, @Nullable BlockPos spot, Component name, boolean leader) {
        Skeleton skeleton = TenantFactory.create(site, EntityTypes.SKELETON, spot, name);

        if (skeleton == null) {
            return null;
        }

        skeleton.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        skeleton.setItemSlot(EquipmentSlot.HEAD, TenantFactory.unbreakableCap(LEAF_GREEN));

        if (leader) {
            skeleton.setItemSlot(EquipmentSlot.CHEST, TenantFactory.dyed(Items.LEATHER_CHESTPLATE, LEAF_GREEN));
        }

        skeleton.reassessWeaponGoal();
        return skeleton;
    }

    private void spawnGuards(List<Mob> tenants, Site site, BlockPos center, int count) {
        for (int i = 0; i < count; i++) {
            BlockPos spot = TenantSpots.near(
                    site.world(),
                    center,
                    NEAR_TRIES,
                    pos -> TenantSpots.isRoofed(site.world(), pos)
            );
            TenantFactory.spawnInto(
                    tenants,
                    site,
                    skeleton(
                            site,
                            spot,
                            Component.translatableWithFallback("new_tenants.name.temple_guard", "Temple Guard"),
                            false
                    )
            );
        }
    }

    private void spawnParrots(Site site, SiteRecord record, BlockPos center, int count) {
        BlockPos roof = TenantSpots.onTop(site.world(), site.box(), TRIES);

        for (int i = 0; i < count; i++) {
            BlockPos spot = roof != null ? TenantSpots.near(site.world(), roof, NEAR_TRIES, pos -> true)
                    : TenantSpots.near(site.world(), center, NEAR_TRIES, pos -> true);
            Parrot parrot = TenantFactory.create(site, EntityTypes.PARROT, spot, null);

            if (parrot != null) {
                site.world().addFreshEntityWithPassengers(parrot);
                record.addCompanion(parrot.getUUID());
            }
        }
    }
}
