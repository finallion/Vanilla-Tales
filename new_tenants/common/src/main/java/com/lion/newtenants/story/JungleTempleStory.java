package com.lion.newtenants.story;

import com.lion.newtenants.site.Site;
import com.lion.newtenants.site.SiteRecord;
import com.lion.newtenants.tenant.TenantFactory;
import com.lion.newtenants.tenant.TenantSpots;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.SkeletonEntity;
import net.minecraft.entity.passive.ParrotEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.village.VillagerProfession;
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
    public BlockBox spotBox(Site site) {
        BlockBox box = site.box();
        return new BlockBox(
                box.getMinX() + WALL_INSET,
                box.getMinY() - BASEMENT_DEPTH,
                box.getMinZ() + WALL_INSET,
                box.getMaxX() - WALL_INSET,
                box.getMaxY(),
                box.getMaxZ() - WALL_INSET
        );
    }

    @Override
    public int hostileCastSize(Site site) {
        return 1 + GUARDS;
    }

    @Override
    public List<MobEntity> spawnHostile(Site site, SiteRecord record) {
        List<MobEntity> tenants = new ArrayList<>();
        BlockPos spot = leaderSpot(site);
        SkeletonEntity keeper = skeleton(
                site,
                spot,
                Text.translatableWithFallback("new_tenants.name.keeper", "Keeper %s", site.name()),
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
    public List<MobEntity> spawnMissing(Site site, SiteRecord record, int missing) {
        List<MobEntity> tenants = new ArrayList<>();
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
    public List<MobEntity> spawnFriendly(Site site, SiteRecord record) {
        List<MobEntity> tenants = new ArrayList<>();
        BlockPos spot = leaderSpot(site);

        if (spot == null) {
            return tenants;
        }

        TenantFactory.spawnInto(
                tenants,
                site,
                TenantFactory.createVillager(site, spot, VillagerProfession.CARTOGRAPHER, 3, Text.literal(site.name()))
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
    private SkeletonEntity skeleton(Site site, @Nullable BlockPos spot, Text name, boolean leader) {
        SkeletonEntity skeleton = TenantFactory.create(site, EntityType.SKELETON, spot, name);

        if (skeleton == null) {
            return null;
        }

        skeleton.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        skeleton.equipStack(EquipmentSlot.HEAD, TenantFactory.unbreakableCap(LEAF_GREEN));

        if (leader) {
            skeleton.equipStack(EquipmentSlot.CHEST, TenantFactory.dyed(Items.LEATHER_CHESTPLATE, LEAF_GREEN));
        }

        skeleton.updateAttackType();
        return skeleton;
    }

    private void spawnGuards(List<MobEntity> tenants, Site site, BlockPos center, int count) {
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
                            Text.translatableWithFallback("new_tenants.name.temple_guard", "Temple Guard"),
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
            ParrotEntity parrot = TenantFactory.create(site, EntityType.PARROT, spot, null);

            if (parrot != null) {
                site.world().spawnEntityAndPassengers(parrot);
                record.addCompanion(parrot.getUuid());
            }
        }
    }
}
