package com.lion.newtenants.story;

import com.lion.newtenants.site.Site;
import com.lion.newtenants.site.SiteRecord;
import com.lion.newtenants.tenant.TenantFactory;
import com.lion.newtenants.tenant.TenantNames;
import com.lion.newtenants.tenant.TenantSpots;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PiglinBrain;
import net.minecraft.entity.mob.PiglinEntity;
import net.minecraft.entity.mob.ZombifiedPiglinEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

final class RuinedPortalStory implements TenantStory {
    private static final int TRIES = 64;
    private static final int NEAR_TRIES = 16;
    private static final int STRAGGLERS = 3;
    private static final String LEADER_NAME = "Grukh the Last";

    @Override
    public String id() {
        return "ruined_portal";
    }

    @Override
    public int hostileCastSize(Site site) {
        return STRAGGLERS;
    }

    @Override
    public List<MobEntity> spawnHostile(Site site, SiteRecord record) {
        List<MobEntity> tenants = new ArrayList<>();
        BlockPos spot = spot(site);
        ZombifiedPiglinEntity leader = straggler(site, spot, LEADER_NAME, true);

        if (leader == null) {
            return tenants;
        }

        TenantFactory.spawnInto(tenants, site, leader);
        spawnStragglers(tenants, site, spot, STRAGGLERS - 1);
        return tenants;
    }

    @Override
    public List<MobEntity> spawnMissing(Site site, SiteRecord record, int missing) {
        List<MobEntity> tenants = new ArrayList<>();
        BlockPos center = TenantFactory.leaderPos(site, record);

        if (center == null) {
            center = spot(site);
        }

        if (center != null) {
            spawnStragglers(tenants, site, center, missing);
        }

        return tenants;
    }

    @Override
    public List<MobEntity> spawnFriendly(Site site, SiteRecord record) {
        List<MobEntity> tenants = new ArrayList<>();
        PiglinEntity piglin = TenantFactory.create(site, EntityType.PIGLIN, spot(site), Text.literal(site.name()));

        if (piglin == null) {
            return tenants;
        }

        piglin.setImmuneToZombification(true);
        piglin.setCanPickUpLoot(true);
        piglin.equipStack(EquipmentSlot.FEET, new ItemStack(Items.GOLDEN_BOOTS));
        TenantFactory.spawnInto(tenants, site, piglin);
        return tenants;
    }

    @Override
    public boolean earnsFriendlyAdvancement(PlayerEntity player) {
        return PiglinBrain.isWearingPiglinSafeArmor(player);
    }

    @Nullable
    private static BlockPos spot(Site site) {
        return TenantSpots.inside(site.world(), site.box(), TRIES, pos -> true);
    }

    @Nullable
    private ZombifiedPiglinEntity straggler(Site site, @Nullable BlockPos spot, String name, boolean leader) {
        ZombifiedPiglinEntity piglin = TenantFactory.create(site, EntityType.ZOMBIFIED_PIGLIN, spot, Text.literal(name));

        if (piglin == null) {
            return null;
        }

        piglin.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
        piglin.equipStack(EquipmentSlot.CHEST, new ItemStack(Items.GOLDEN_CHESTPLATE));
        piglin.equipStack(EquipmentSlot.LEGS, new ItemStack(Items.GOLDEN_LEGGINGS));
        piglin.equipStack(EquipmentSlot.FEET, new ItemStack(Items.GOLDEN_BOOTS));

        if (leader) {
            piglin.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SWORD));
        }

        return piglin;
    }

    private void spawnStragglers(List<MobEntity> tenants, Site site, BlockPos center, int count) {
        for (int i = 1; i <= count; i++) {
            BlockPos spot = TenantSpots.near(site.world(), center, NEAR_TRIES, pos -> true);
            TenantFactory.spawnInto(tenants, site, straggler(site, spot, TenantNames.pick(site.key(), i), false));
        }
    }
}
