package com.lion.newtenants.story;

import com.lion.newtenants.site.Site;
import com.lion.newtenants.site.SiteRecord;
import com.lion.newtenants.tenant.TenantFactory;
import com.lion.newtenants.tenant.TenantNames;
import com.lion.newtenants.tenant.TenantSpots;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
    public List<Mob> spawnHostile(Site site, SiteRecord record) {
        List<Mob> tenants = new ArrayList<>();
        BlockPos spot = spot(site);
        ZombifiedPiglin leader = straggler(site, spot, LEADER_NAME, true);

        if (leader == null) {
            return tenants;
        }

        TenantFactory.spawnInto(tenants, site, leader);
        spawnStragglers(tenants, site, spot, STRAGGLERS - 1);
        return tenants;
    }

    @Override
    public List<Mob> spawnMissing(Site site, SiteRecord record, int missing) {
        List<Mob> tenants = new ArrayList<>();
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
    public List<Mob> spawnFriendly(Site site, SiteRecord record) {
        List<Mob> tenants = new ArrayList<>();
        Piglin piglin = TenantFactory.create(site, EntityTypes.PIGLIN, spot(site), Component.literal(site.name()));

        if (piglin == null) {
            return tenants;
        }

        piglin.setImmuneToZombification(true);
        piglin.setCanPickUpLoot(true);
        piglin.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.GOLDEN_BOOTS));
        TenantFactory.spawnInto(tenants, site, piglin);
        return tenants;
    }

    @Override
    public boolean earnsFriendlyAdvancement(Player player) {
        return PiglinAi.isWearingSafeArmor(player);
    }

    @Nullable
    private static BlockPos spot(Site site) {
        return TenantSpots.inside(site.world(), site.box(), TRIES, pos -> true);
    }

    @Nullable
    private ZombifiedPiglin straggler(Site site, @Nullable BlockPos spot, String name, boolean leader) {
        ZombifiedPiglin piglin = TenantFactory.create(site, EntityTypes.ZOMBIFIED_PIGLIN, spot, Component.literal(name));

        if (piglin == null) {
            return null;
        }

        piglin.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
        piglin.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.GOLDEN_CHESTPLATE));
        piglin.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.GOLDEN_LEGGINGS));
        piglin.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.GOLDEN_BOOTS));

        if (leader) {
            piglin.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SWORD));
        }

        return piglin;
    }

    private void spawnStragglers(List<Mob> tenants, Site site, BlockPos center, int count) {
        for (int i = 1; i <= count; i++) {
            BlockPos spot = TenantSpots.near(site.world(), center, NEAR_TRIES, pos -> true);
            TenantFactory.spawnInto(tenants, site, straggler(site, spot, TenantNames.pick(site.key(), i), false));
        }
    }
}
