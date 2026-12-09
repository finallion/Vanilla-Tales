package com.lion.newtenants.story;

import com.lion.newtenants.site.Site;
import com.lion.newtenants.tenant.TenantFactory;
import com.lion.newtenants.tenant.TenantNames;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.registry.RegistryKey;
import net.minecraft.village.VillagerProfession;

import java.util.List;

/// A story whose tenants live all over a large structure. Each tenant keeps its own spawn spot as home.
abstract class BoxStory implements TenantStory {
    protected static final int PIECE_TRIES = 24;

    @Override
    public BlockPos anchor(Site site) {
        return site.box().getCenter();
    }

    @Override
    public BlockPos home(Site site, MobEntity mob) {
        return mob.getBlockPos();
    }

    @Override
    public boolean lightsInterior() {
        return true;
    }

    /// The roll is the same for the same site on every call.
    protected static int rollCount(Site site, long salt, int min, int max) {
        return site.random(salt).nextBetween(min, max);
    }

    protected static void spawnResidents(
            List<MobEntity> tenants,
            Site site,
            List<BlockPos> spots,
            List<RegistryKey<VillagerProfession>> professions,
            int firstNameIndex,
            int minLevel,
            int maxLevel
    ) {
        Random random = site.world().getRandom();
        for (int i = 0; i < spots.size(); i++) {
            VillagerEntity villager = TenantFactory.createVillager(
                    site,
                    spots.get(i),
                    professions.get(random.nextInt(professions.size())),
                    random.nextBetween(minLevel, maxLevel),
                    Text.literal(TenantNames.pick(site.key(), firstNameIndex + i))
            );
            TenantFactory.spawnInto(tenants, site, villager);
        }
    }
}
