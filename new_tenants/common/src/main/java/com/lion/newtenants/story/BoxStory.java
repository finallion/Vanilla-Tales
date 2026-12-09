package com.lion.newtenants.story;

import com.lion.newtenants.site.Site;
import com.lion.newtenants.tenant.TenantFactory;
import com.lion.newtenants.tenant.TenantNames;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;

import java.util.List;

/// A story whose tenants live all over a large structure. Each tenant keeps its own spawn spot as home.
abstract class BoxStory implements TenantStory {
    protected static final int PIECE_TRIES = 24;

    @Override
    public BlockPos anchor(Site site) {
        return site.box().getCenter();
    }

    @Override
    public BlockPos home(Site site, Mob mob) {
        return mob.blockPosition();
    }

    @Override
    public boolean lightsInterior() {
        return true;
    }

    /// The roll is the same for the same site on every call.
    protected static int rollCount(Site site, long salt, int min, int max) {
        return site.random(salt).nextIntBetweenInclusive(min, max);
    }

    protected static void spawnResidents(
            List<Mob> tenants,
            Site site,
            List<BlockPos> spots,
            List<ResourceKey<VillagerProfession>> professions,
            int firstNameIndex,
            int minLevel,
            int maxLevel
    ) {
        RandomSource random = site.world().getRandom();
        for (int i = 0; i < spots.size(); i++) {
            Villager villager = TenantFactory.createVillager(
                    site,
                    spots.get(i),
                    professions.get(random.nextInt(professions.size())),
                    random.nextIntBetweenInclusive(minLevel, maxLevel),
                    Component.literal(TenantNames.pick(site.key(), firstNameIndex + i))
            );
            TenantFactory.spawnInto(tenants, site, villager);
        }
    }
}
