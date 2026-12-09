package com.lion.newtenants.site;

import com.lion.newtenants.config.NewTenantsConfig;
import com.lion.newtenants.story.TenantStory;
import com.lion.newtenants.tenant.Interior;
import com.lion.newtenants.tenant.TenantFactory;
import com.lion.newtenants.tenant.TenantSpots;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

public final class SiteManager {
    private static final int CHECK_INTERVAL = 100;
    private static final int WATCH_RANGE = 48;
    private static final int MAX_SPAWN_TRIES = 3;
    private static final long RESPAWN_DELAY = 24000L;
    private static final long TENANT_SALT = 0xC2B2AE3D27D4EB4FL;
    private static final int LIGHT_SPACING = 6;
    private static final int BRIGHT_LIGHT = 8;

    private SiteManager() {}

    public static void tick(ServerLevel world) {
        NewTenantsConfig config = NewTenantsConfig.get();

        if (!config.enabled) {
            return;
        }

        long time = world.getGameTime();

        if (time % CHECK_INTERVAL != 0) {
            return;
        }

        Set<Long> processed = new HashSet<>();
        for (ServerPlayer player : List.copyOf(world.players())) {
            if (player.isSpectator()) {
                continue;
            }

            for (Site site : SiteFinder.near(world, player.position(), config.spawnRange)) {
                if (processed.add(site.key())) {
                    process(site);
                }
            }
        }
    }

    public static boolean forceSpawn(Site site) {
        Variant variant = rollVariant(site);
        reset(site);
        Site focused = SiteFinder.withVariant(site, variant);
        SiteState state = SiteState.get(focused.world());
        return spawn(state, focused, state.create(focused, variant));
    }

    public static void reset(Site site) {
        SiteState state = SiteState.get(site.world());
        SiteRecord record = state.peek(site.key());

        if (record == null) {
            return;
        }

        for (UUID uuid : record.tenants) {
            Entity entity = site.world().getEntity(uuid);

            if (entity != null) {
                entity.discard();
            }
        }
        discardCompanions(site, record);
        BlockJournal.discardDecor(site.world(), AABB.of(site.bounds()).inflate(1));
        record.changes.restore(site.world());
        state.remove(site.key());
    }

    private static void discardCompanions(Site site, SiteRecord record) {
        for (UUID uuid : record.companions) {
            Entity entity = site.world().getEntity(uuid);

            if (entity != null) {
                entity.discard();
            }
        }
    }

    private static void placeLights(Site site, SiteRecord record) {
        if (site.story().lightsInterior()) {
            if (record.variant == Variant.FRIENDLY) {
                InteriorLights.lightPieces(site, record);
            }

            return;
        }

        BlockState lantern = (record.variant == Variant.HOSTILE ? Blocks.SOUL_LANTERN : Blocks.LANTERN)
                .defaultBlockState();
        lightFloors(site, record, lantern);
    }

    /// Each floor level gets one light before any level gets a second one.
    private static void lightFloors(Site site, SiteRecord record, BlockState lantern) {
        int wanted = site.story().lightCount();

        if (wanted <= 0) {
            return;
        }

        ServerLevel world = site.world();
        RandomSource random = world.getRandom();
        Set<BlockPos> candidates = new LinkedHashSet<>();
        for (BoundingBox box : site.story().lightBoxes(site)) {
            candidates.addAll(TenantSpots.corners(world, box));
        }

        Map<Integer, List<BlockPos>> floors = new TreeMap<>();
        for (BlockPos corner : candidates) {
            if (world.getBrightness(LightLayer.BLOCK, corner) >= BRIGHT_LIGHT) {
                continue;
            }

            floors.computeIfAbsent(corner.getY(), y -> new ArrayList<>()).add(corner);
        }
        floors.replaceAll((y, corners) -> Util.toShuffledList(corners.stream(), random));

        boolean placed = true;
        while (placed && record.lights.size() < wanted) {
            placed = false;
            for (List<BlockPos> corners : floors.values()) {
                BlockPos pos = nextSpacedCorner(corners, record.lights);

                if (pos == null || !lantern.canSurvive(world, pos)) {
                    continue;
                }

                record.changes.set(world, pos, lantern);
                record.lights.add(pos);
                placed = true;

                if (record.lights.size() >= wanted) {
                    return;
                }
            }
        }
    }

    @Nullable
    private static BlockPos nextSpacedCorner(List<BlockPos> corners, List<BlockPos> lights) {
        while (!corners.isEmpty()) {
            BlockPos pos = corners.remove(corners.size() - 1);

            if (lights.stream().noneMatch(light -> light.closerThan(pos, LIGHT_SPACING))) {
                return pos;
            }
        }
        return null;
    }

    public static int countAlive(Site site, SiteRecord record) {
        int alive = 0;
        for (UUID uuid : record.tenants) {
            if (site.world().getEntity(uuid) != null) {
                alive++;
            }
        }
        return alive;
    }

    private static void process(Site site) {
        if (!Interior.isLoaded(site.world(), site.box())) {
            return;
        }

        SiteState state = SiteState.get(site.world());
        SiteRecord record = state.peek(site.key());

        if (record == null) {
            record = state.create(site, rollVariant(site));
            record.empty = !rollTenants(site);
            state.setDirty();
        }

        if (record.empty) {
            return;
        }

        if (isBlockedByPeaceful(site, record)) {
            resetForPeaceful(state, site, record);
            return;
        }

        if (!record.spawned) {
            if (isResolvedExternally(site, record)) {
                record.spawned = true;
                record.resolved = true;
                state.setDirty();
                return;
            }

            if (!isUnseenSpawnWindow(site)) {
                return;
            }

            if (!spawn(state, site, record)) {
                recordFailedSpawn(state, record);
            }

            return;
        }

        maintain(state, site, record);
    }

    private static boolean isResolvedExternally(Site site, SiteRecord record) {
        return record.variant == Variant.HOSTILE && site.story().isResolvedExternally(site);
    }

    private static boolean isBlockedByPeaceful(Site site, SiteRecord record) {
        return record.variant == Variant.HOSTILE && site.world().getDifficulty() == Difficulty.PEACEFUL;
    }

    private static void resetForPeaceful(SiteState state, Site site, SiteRecord record) {
        if (record.dropped) {
            if (record.resolved && record.tenants.isEmpty()) {
                return;
            }

            record.clearTenants();
            record.resolved = true;
            state.setDirty();
            return;
        }

        if (!record.spawned || record.resolved || record.tenants.isEmpty()) {
            return;
        }

        for (UUID uuid : record.tenants) {
            Entity entity = site.world().getEntity(uuid);

            if (entity != null) {
                entity.discard();
            }
        }
        record.clearTenants();
        record.spawned = false;
        state.setDirty();
    }

    private static void recordFailedSpawn(SiteState state, SiteRecord record) {
        record.spawnTries++;

        if (record.spawnTries >= MAX_SPAWN_TRIES) {
            record.spawned = true;
            record.resolved = true;
        }

        state.setDirty();
    }

    public static Variant rollVariant(Site site) {
        return roll(site.world(), site.key(), site.story(), site.start());
    }

    public static boolean rollTenants(Site site) {
        return site.random(TENANT_SALT).nextDouble() < NewTenantsConfig.get().tenantChance;
    }

    static Variant roll(ServerLevel world, long key, TenantStory story, StructureStart start) {
        boolean hostile = Site.seeded(world, key, 0L).nextDouble() < NewTenantsConfig.get().hostileChance;
        return story.adjustVariant(world, start, hostile ? Variant.HOSTILE : Variant.FRIENDLY);
    }

    private static boolean spawn(SiteState state, Site site, SiteRecord record) {
        TenantStory story = site.story();
        List<Mob> tenants = record.variant == Variant.HOSTILE ? story.spawnHostile(site, record)
                : story.spawnFriendly(site, record);

        if (tenants.isEmpty()) {
            return false;
        }

        record.clearTenants();
        for (Mob tenant : tenants) {
            record.addTenant(tenant.getUUID(), tenant.getHomePosition());
        }
        record.leader = tenants.get(0).getUUID();
        record.spawned = true;
        record.spawnTries = 0;
        record.resolved = false;
        record.dropped = false;
        record.lastDeath = SiteRecord.NO_TIME;
        story.furnish(site, record);

        if (!record.lit) {
            record.lit = true;
            placeLights(site, record);
        }

        state.setDirty();
        return true;
    }

    private static void maintain(SiteState state, Site site, SiteRecord record) {
        if (record.variant == Variant.FRIENDLY) {
            site.story().maintainFriendly(site, record, state);

            if (site.story().lightsInterior() && InteriorLights.lightPieces(site, record)) {
                state.setDirty();
            }
        } else {
            site.story().maintainHostile(site, record, state);
        }

        if (record.resolved) {
            return;
        }

        rehome(state, site, record);

        if (record.variant == Variant.HOSTILE) {
            respawnMissing(state, site, record);
        }
    }

    private static void respawnMissing(SiteState state, Site site, SiteRecord record) {
        int missing = site.story().hostileCastSize(site) - record.tenants.size();

        if (missing <= 0 || record.dropped || record.lastDeath == SiteRecord.NO_TIME
                || !NewTenantsConfig.get().respawn) {
            return;
        }

        if (site.world().getGameTime() - record.lastDeath < RESPAWN_DELAY || !isUnseenSpawnWindow(site)) {
            return;
        }

        List<Mob> added = site.story().spawnMissing(site, record, missing);

        if (added.isEmpty()) {
            return;
        }

        for (Mob mob : added) {
            record.addTenant(mob.getUUID(), mob.getHomePosition());
        }

        if (added.size() >= missing) {
            record.lastDeath = SiteRecord.NO_TIME;
        }

        state.setDirty();
    }

    private static boolean isUnseenSpawnWindow(Site site) {
        double reach = NewTenantsConfig.get().spawnRange;
        boolean inReach = false;
        for (ServerPlayer player : site.world().players()) {
            if (player.isSpectator()) {
                continue;
            }

            double distanceSq = SiteFinder.distanceSq(site.box(), player.position());

            if (distanceSq <= (double) WATCH_RANGE * WATCH_RANGE) {
                return false;
            }

            if (distanceSq <= reach * reach) {
                inReach = true;
            }
        }
        return inReach;
    }

    /// Set the position target when the mob has none.
    private static void rehome(SiteState state, Site site, SiteRecord record) {
        for (UUID uuid : record.tenants) {
            Entity entity = site.world().getEntity(uuid);

            if (!(entity instanceof Mob mob) || mob.hasHome()) {
                continue;
            }

            BlockPos home = record.home(uuid);

            if (home == null) {
                home = site.story().home(site, mob);
                record.setHome(uuid, home);
                state.setDirty();
            }

            mob.setHomeTo(home, TenantFactory.homeRadius(site));
        }
    }
}
