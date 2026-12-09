package com.lion.newtenants.tenant;

import com.lion.newtenants.mixin.VillagerEntityInvoker;
import com.lion.newtenants.site.Site;
import com.lion.newtenants.site.SiteRecord;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.npc.villager.VillagerType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class TenantFactory {
    public static final String TAG = "new_tenants_tenant";

    private TenantFactory() {}

    @Nullable
    public static <T extends Mob> T create(
            Site site,
            EntityType<T> type,
            @Nullable BlockPos pos,
            @Nullable Component name
    ) {
        if (pos == null) {
            return null;
        }

        ServerLevel world = site.world();
        T mob = type.create(world, EntitySpawnReason.EVENT);

        if (mob == null) {
            return null;
        }

        mob.snapTo(
                pos.getX() + 0.5,
                pos.getY(),
                pos.getZ() + 0.5,
                world.getRandom().nextFloat() * 360.0f,
                0.0f
        );

        if (!world.noCollision(mob)) {
            return null;
        }

        mob.finalizeSpawn(world, world.getCurrentDifficultyAt(pos), EntitySpawnReason.EVENT, null);
        mob.setBaby(false);
        mob.stopRiding();
        mob.ejectPassengers();
        clearGear(mob);
        mob.setCanPickUpLoot(false);
        adopt(site, mob, name);
        return mob;
    }

    public static void adopt(Site site, Mob mob, @Nullable Component name) {
        if (name != null) {
            mob.setCustomName(name);
            mob.setCustomNameVisible(true);
        }

        mob.setPersistenceRequired();
        mob.addTag(TAG);
        mob.setHomeTo(site.story().home(site, mob), homeRadius(site));
    }

    public static int homeRadius(Site site) {
        double diagonal = Math.hypot(site.box().getXSpan(), site.box().getZSpan());
        return Math.max(1, (int) Math.ceil(diagonal / 2.0));
    }

    @Nullable
    public static BlockPos leaderPos(Site site, SiteRecord record) {
        Entity leader = record.leader == null ? null : site.world().getEntity(record.leader);
        return leader == null ? null : leader.blockPosition();
    }

    public static void spawnInto(List<Mob> tenants, Site site, @Nullable Mob mob) {
        if (mob == null) {
            return;
        }

        site.world().addFreshEntityWithPassengers(mob);
        tenants.add(mob);
    }

    @Nullable
    public static Villager createVillager(
            Site site,
            BlockPos pos,
            ResourceKey<VillagerProfession> profession,
            int level,
            Component name
    ) {
        Villager villager = create(site, EntityTypes.VILLAGER, pos, name);

        if (villager == null) {
            return null;
        }

        RegistryAccess registries = site.world().registryAccess();
        VillagerData data = villager.getVillagerData()
                .withType(registries, VillagerType.byBiome(site.world().getBiome(pos)))
                .withProfession(registries, profession)
                .withLevel(1);
        villager.setVillagerData(data);
        villager.getOffers();
        for (int next = 2; next <= level; next++) {
            villager.setVillagerData(data.withLevel(next));
            ((VillagerEntityInvoker) villager).newTenants$fillRecipes(site.world());
        }
        villager.setVillagerXp(VillagerData.getMinXpPerLevel(level));
        return villager;
    }

    public static void clearGear(Mob mob) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            mob.setItemSlot(slot, ItemStack.EMPTY);

            if (slot != EquipmentSlot.SADDLE) {
                mob.setDropChance(slot, 0.0f);
            }
        }
    }

    public static ItemStack unbreakableCap(int color) {
        ItemStack cap = dyed(Items.LEATHER_HELMET, color);
        cap.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
        return cap;
    }

    public static ItemStack dyed(Item item, int color) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.DYED_COLOR, new DyedItemColor(color));
        return stack;
    }
}
