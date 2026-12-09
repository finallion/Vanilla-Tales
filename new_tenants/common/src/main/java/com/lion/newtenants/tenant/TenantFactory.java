package com.lion.newtenants.tenant;

import com.lion.newtenants.mixin.VillagerEntityInvoker;
import com.lion.newtenants.site.Site;
import com.lion.newtenants.site.SiteRecord;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Unit;
import net.minecraft.util.math.BlockPos;
import net.minecraft.village.VillagerData;
import net.minecraft.village.VillagerProfession;
import net.minecraft.village.VillagerType;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class TenantFactory {
    public static final String TAG = "new_tenants_tenant";

    private TenantFactory() {}

    @Nullable
    public static <T extends MobEntity> T create(
            Site site,
            EntityType<T> type,
            @Nullable BlockPos pos,
            @Nullable Text name
    ) {
        if (pos == null) {
            return null;
        }

        ServerWorld world = site.world();
        T mob = type.create(world, SpawnReason.EVENT);

        if (mob == null) {
            return null;
        }

        mob.refreshPositionAndAngles(
                pos.getX() + 0.5,
                pos.getY(),
                pos.getZ() + 0.5,
                world.getRandom().nextFloat() * 360.0f,
                0.0f
        );

        if (!world.isSpaceEmpty(mob)) {
            return null;
        }

        mob.initialize(world, world.getLocalDifficulty(pos), SpawnReason.EVENT, null);
        mob.setBaby(false);
        mob.stopRiding();
        mob.removeAllPassengers();
        clearGear(mob);
        mob.setCanPickUpLoot(false);
        adopt(site, mob, name);
        return mob;
    }

    public static void adopt(Site site, MobEntity mob, @Nullable Text name) {
        if (name != null) {
            mob.setCustomName(name);
            mob.setCustomNameVisible(true);
        }

        mob.setPersistent();
        mob.addCommandTag(TAG);
        mob.setPositionTarget(site.story().home(site, mob), homeRadius(site));
    }

    public static int homeRadius(Site site) {
        double diagonal = Math.hypot(site.box().getBlockCountX(), site.box().getBlockCountZ());
        return Math.max(1, (int) Math.ceil(diagonal / 2.0));
    }

    @Nullable
    public static BlockPos leaderPos(Site site, SiteRecord record) {
        Entity leader = record.leader == null ? null : site.world().getEntity(record.leader);
        return leader == null ? null : leader.getBlockPos();
    }

    public static void spawnInto(List<MobEntity> tenants, Site site, @Nullable MobEntity mob) {
        if (mob == null) {
            return;
        }

        site.world().spawnEntityAndPassengers(mob);
        tenants.add(mob);
    }

    @Nullable
    public static VillagerEntity createVillager(
            Site site,
            BlockPos pos,
            RegistryKey<VillagerProfession> profession,
            int level,
            Text name
    ) {
        VillagerEntity villager = create(site, EntityType.VILLAGER, pos, name);

        if (villager == null) {
            return null;
        }

        DynamicRegistryManager registries = site.world().getRegistryManager();
        VillagerData data = villager.getVillagerData()
                .withType(registries, VillagerType.forBiome(site.world().getBiome(pos)))
                .withProfession(registries, profession)
                .withLevel(1);
        villager.setVillagerData(data);
        villager.getOffers();
        for (int next = 2; next <= level; next++) {
            villager.setVillagerData(data.withLevel(next));
            ((VillagerEntityInvoker) villager).newTenants$fillRecipes(site.world());
        }
        villager.setExperience(VillagerData.getLowerLevelExperience(level));
        return villager;
    }

    public static void clearGear(MobEntity mob) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            mob.equipStack(slot, ItemStack.EMPTY);

            if (slot != EquipmentSlot.SADDLE) {
                mob.setEquipmentDropChance(slot, 0.0f);
            }
        }
    }

    public static ItemStack unbreakableCap(int color) {
        ItemStack cap = dyed(Items.LEATHER_HELMET, color);
        cap.set(DataComponentTypes.UNBREAKABLE, Unit.INSTANCE);
        return cap;
    }

    public static ItemStack dyed(Item item, int color) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponentTypes.DYED_COLOR, new DyedColorComponent(color));
        return stack;
    }
}
