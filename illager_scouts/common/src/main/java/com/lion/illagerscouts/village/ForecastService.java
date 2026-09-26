package com.lion.illagerscouts.village;

import com.lion.illagerscouts.IllagerScouts;
import com.lion.illagerscouts.access.ScoutData;
import com.lion.illagerscouts.advancement.Advancements;
import com.lion.illagerscouts.config.IllagerScoutsConfig;
import com.lion.illagerscouts.state.ScoutForecastState;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.mob.PatrolEntity;
import net.minecraft.entity.mob.PillagerEntity;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.item.FilledMapItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.map.MapIcon;
import net.minecraft.item.map.MapState;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.SpawnHelper;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.poi.PointOfInterestStorage;
import net.minecraft.world.poi.PointOfInterestTypes;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

public final class ForecastService {
    private static final TagKey<Structure> SCOUT_MAP_TARGET =
            TagKey.of(RegistryKeys.STRUCTURE, new Identifier(IllagerScouts.MOD_ID, "scout_map_target"));

    private static final int RING_SAMPLES = 24;
    private static final int POST_MIN_RADIUS = 24;
    private static final int POST_MAX_RADIUS = 48;
    private static final int LEADER_CANDIDATES = 10;
    private static final int LEADER_MIN_DISTANCE = 40;
    private static final int LEADER_MAX_DISTANCE = 56;
    private static final double LEADER_ANGLE_SPREAD_DEGREES = 45.0;
    private static final double PATROL_PLAYER_RANGE = 128.0;
    private static final long EXPIRE_AFTER_TICKS = 5L * 24000L;
    private static final int WORLD_TICK_INTERVAL = 20;

    private static final Map<ServerWorld, Long> LAST_WORLD_TICK_TIME = new WeakHashMap<>();

    private ForecastService() {}

    public enum Result {
        CREATED, NO_VILLAGE, ALREADY_FORECAST, NO_LOOKOUT, SPAWN_FAILED
    }

    public static Result createForecast(ServerWorld world, BlockPos pos, Random random) {
        if (world.getRegistryKey() != World.OVERWORLD) {
            return Result.NO_VILLAGE;
        }
        BlockPos bell = findNearestBell(world, pos, IllagerScoutsConfig.get().villageSearchRadius);
        if (bell == null) {
            return Result.NO_VILLAGE;
        }
        ScoutForecastState state = ScoutForecastState.get(world);
        long bellKey = bell.asLong();
        if (state.has(bellKey)) {
            return Result.ALREADY_FORECAST;
        }
        BlockPos post = findScoutPost(world, bell, random);
        if (post == null) {
            return Result.NO_LOOKOUT;
        }
        PillagerEntity scout = spawnScout(world, post, bell);
        if (scout == null) {
            return Result.SPAWN_FAILED;
        }
        long due = world.getTime() + (long) IllagerScoutsConfig.get().leadDays * 24000L;
        state.put(bellKey, new ScoutForecastState.Forecast(due, scout.getUuid(), post.asLong()));
        return Result.CREATED;
    }

    /// Carpet's `/tick freeze` still fires the world tick event; skip it when time has not moved.
    public static void onEndWorldTick(ServerWorld world) {
        if (world.getRegistryKey() != World.OVERWORLD) {
            return;
        }
        long now = world.getTime();
        Long last = LAST_WORLD_TICK_TIME.put(world, now);
        if (last != null && last == now) {
            return;
        }
        if (now % WORLD_TICK_INTERVAL != 0) {
            return;
        }
        tickForecasts(world);
    }

    public static void onLivingDeath(LivingEntity entity, DamageSource damageSource) {
        if (!(entity instanceof PillagerEntity scout) || ((ScoutData) scout).illagerScouts$getBell() == null) {
            return;
        }
        if (!(entity.getWorld() instanceof ServerWorld world)) {
            return;
        }
        Entity attacker = damageSource.getAttacker();
        ServerPlayerEntity killer = attacker instanceof ServerPlayerEntity player && !player.isSpectator() ? player : null;
        handleScoutDeath(world, scout, killer);
    }

    public static void tickForecasts(ServerWorld world) {
        ScoutForecastState state = ScoutForecastState.get(world);
        long now = world.getTime();
        for (Map.Entry<Long, ScoutForecastState.Forecast> entry : state.snapshot().entrySet()) {
            ScoutForecastState.Forecast forecast = entry.getValue();
            if (now < forecast.dueTick()) {
                continue;
            }
            if (now - forecast.dueTick() > EXPIRE_AFTER_TICKS) {
                state.remove(entry.getKey());
                continue;
            }
            triggerPatrol(world, entry.getKey(), forecast, state);
        }
    }

    public static boolean triggerPatrol(ServerWorld world, long bellKey, ScoutForecastState.Forecast forecast, ScoutForecastState state) {
        BlockPos bell = BlockPos.fromLong(bellKey);
        BlockPos post = BlockPos.fromLong(forecast.scoutPost());
        if (!spawnPatrolGroup(world, bell, post)) {
            return false;
        }
        removeScoutEntity(world, forecast.scoutUuid());
        state.remove(bellKey);
        return true;
    }

    public static void handleScoutDeath(ServerWorld world, PillagerEntity scout, ServerPlayerEntity killer) {
        ScoutForecastState.get(world).removeForScout(scout.getUuid());
        if (killer != null) {
            dropScoutMap(world, scout, killer);
        }
    }

    private static BlockPos findNearestBell(ServerWorld world, BlockPos pos, int radius) {
        if (!allChunksLoaded(world, pos, radius)) {
            return null;
        }
        return world.getPointOfInterestStorage()
                .getNearestPosition(entry -> entry.matchesKey(PointOfInterestTypes.MEETING), pos, radius, PointOfInterestStorage.OccupationStatus.ANY)
                .orElse(null);
    }

    /// The POI search below scans this same chunk square; an unloaded chunk in it forces a disk read.
    private static boolean allChunksLoaded(ServerWorld world, BlockPos pos, int radius) {
        int chunkRadius = Math.floorDiv(radius, 16) + 1;
        int centerX = pos.getX() >> 4;
        int centerZ = pos.getZ() >> 4;
        for (int x = centerX - chunkRadius; x <= centerX + chunkRadius; x++) {
            for (int z = centerZ - chunkRadius; z <= centerZ + chunkRadius; z++) {
                if (!world.isChunkLoaded(x, z)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static BlockPos findScoutPost(ServerWorld world, BlockPos bell, Random random) {
        BlockPos best = null;
        int bestHeight = Integer.MIN_VALUE;
        for (int i = 0; i < RING_SAMPLES; i++) {
            double angle = i * (2.0 * Math.PI / RING_SAMPLES);
            int radius = POST_MIN_RADIUS + random.nextInt(POST_MAX_RADIUS - POST_MIN_RADIUS + 1);
            int x = bell.getX() + (int) Math.round(Math.cos(angle) * radius);
            int z = bell.getZ() + (int) Math.round(Math.sin(angle) * radius);
            BlockPos column = new BlockPos(x, bell.getY(), z);
            if (!world.isChunkLoaded(column)) {
                continue;
            }
            BlockPos top = world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, column);
            if (top.getY() > bestHeight && isGoodLookout(world, top)) {
                bestHeight = top.getY();
                best = top;
            }
        }
        return best;
    }

    private static boolean isGoodLookout(ServerWorld world, BlockPos top) {
        BlockPos ground = top.down();
        BlockState groundState = world.getBlockState(ground);
        if (!groundState.getFluidState().isEmpty()) {
            return false;
        }
        if (!groundState.isSideSolidFullSquare(world, ground, Direction.UP)) {
            return false;
        }
        return world.isSkyVisible(top);
    }

    private static PillagerEntity spawnScout(ServerWorld world, BlockPos post, BlockPos bell) {
        PillagerEntity scout = EntityType.PILLAGER.create(world);
        if (scout == null) {
            return null;
        }
        scout.refreshPositionAndAngles(post, 0.0F, 0.0F);
        scout.initialize(world, world.getLocalDifficulty(post), SpawnReason.PATROL, null, null);
        scout.setPatrolLeader(false);
        scout.setAbleToJoinRaid(false);
        scout.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.SPYGLASS));
        scout.setEquipmentDropChance(EquipmentSlot.MAINHAND, 0.0F);
        scout.setPersistent();
        scout.setCustomName(Text.translatableWithFallback("illager_scouts.entity.scout.name", "Illager Scout"));
        ScoutData data = (ScoutData) scout;
        data.illagerScouts$setBell(bell);
        data.illagerScouts$setPost(post);
        world.spawnEntityAndPassengers(scout);
        return scout;
    }

    private static BlockPos findLeaderSpot(ServerWorld world, BlockPos bell, BlockPos post, Random random) {
        double baseAngle = Math.atan2(post.getZ() - bell.getZ(), post.getX() - bell.getX());
        for (int i = 0; i < LEADER_CANDIDATES; i++) {
            double angle = baseAngle + Math.toRadians((random.nextDouble() * 2.0 - 1.0) * LEADER_ANGLE_SPREAD_DEGREES);
            int distance = LEADER_MIN_DISTANCE + random.nextInt(LEADER_MAX_DISTANCE - LEADER_MIN_DISTANCE + 1);
            int x = bell.getX() + (int) Math.round(Math.cos(angle) * distance);
            int z = bell.getZ() + (int) Math.round(Math.sin(angle) * distance);
            BlockPos column = new BlockPos(x, bell.getY(), z);
            if (!world.isChunkLoaded(column)) {
                continue;
            }
            BlockPos candidate = world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, column);
            if (canSpawnPillagerAt(world, candidate, random)) {
                return candidate;
            }
        }
        return null;
    }

    private static boolean spawnPatrolGroup(ServerWorld world, BlockPos bell, BlockPos post) {
        Random random = world.random;
        BlockPos leaderSpot = findLeaderSpot(world, bell, post, random);
        if (leaderSpot == null) {
            return false;
        }
        if (!world.isPlayerInRange(leaderSpot.getX() + 0.5, leaderSpot.getY() + 0.5, leaderSpot.getZ() + 0.5, PATROL_PLAYER_RANGE)) {
            return false;
        }
        int count = (int) Math.ceil(world.getLocalDifficulty(leaderSpot).getLocalDifficulty()) + 1;
        BlockPos.Mutable mutable = leaderSpot.mutableCopy();
        for (int i = 0; i < count; i++) {
            if (i > 0) {
                mutable.setX(mutable.getX() + random.nextInt(5) - random.nextInt(5));
                mutable.setZ(mutable.getZ() + random.nextInt(5) - random.nextInt(5));
                mutable.setY(world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, mutable).getY());
                if (!canSpawnPillagerAt(world, mutable, random)) {
                    continue;
                }
            }
            PillagerEntity pillager = EntityType.PILLAGER.create(world);
            if (pillager == null) {
                continue;
            }
            if (i == 0) {
                pillager.setPatrolLeader(true);
            }
            pillager.refreshPositionAndAngles(mutable, 0.0F, 0.0F);
            pillager.initialize(world, world.getLocalDifficulty(mutable), SpawnReason.PATROL, null, null);
            pillager.setPatrolTarget(bell);
            world.spawnEntityAndPassengers(pillager);
        }
        return true;
    }

    private static boolean canSpawnPillagerAt(ServerWorld world, BlockPos pos, Random random) {
        if (!world.isChunkLoaded(pos)) {
            return false;
        }
        BlockState state = world.getBlockState(pos);
        return SpawnHelper.isClearForSpawn(world, pos, state, state.getFluidState(), EntityType.PILLAGER)
                && PatrolEntity.canSpawn(EntityType.PILLAGER, world, SpawnReason.PATROL, pos, random);
    }

    public static void removeIfOrphaned(ServerWorld world, PillagerEntity scout, BlockPos bell) {
        ScoutForecastState.Forecast forecast = ScoutForecastState.get(world).get(bell.asLong());
        if (forecast != null && forecast.scoutUuid().equals(scout.getUuid())) {
            return;
        }
        discardScout(world, scout);
    }

    private static void removeScoutEntity(ServerWorld world, UUID scoutUuid) {
        Entity entity = world.getEntity(scoutUuid);
        if (entity != null) {
            discardScout(world, entity);
        }
    }

    private static void discardScout(ServerWorld world, Entity entity) {
        world.spawnParticles(ParticleTypes.POOF, entity.getX(), entity.getY() + 1.0, entity.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
        entity.discard();
    }

    private static void dropScoutMap(ServerWorld world, PillagerEntity scout, ServerPlayerEntity killer) {
        BlockPos pos = scout.getBlockPos();
        BlockPos target = world.locateStructure(SCOUT_MAP_TARGET, pos, 50, false);
        if (target == null) {
            return;
        }
        ItemStack map = FilledMapItem.createMap(world, target.getX(), target.getZ(), (byte) 2, true, true);
        FilledMapItem.fillExplorationMap(world, map);
        MapState.addDecorationsNbt(map, target, "+", MapIcon.Type.RED_X);
        map.setCustomName(Text.translatableWithFallback("illager_scouts.item.scouts_map.name", "Scout's Map"));
        world.spawnEntity(new ItemEntity(world, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, map));
        Advancements.grant(killer, "shoot_the_messenger");
    }

    public static Long nearestForecastBell(ServerWorld world, BlockPos pos) {
        Long nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (Long bellKey : ScoutForecastState.get(world).snapshot().keySet()) {
            double distance = BlockPos.fromLong(bellKey).getSquaredDistance(pos);
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = bellKey;
            }
        }
        return nearest;
    }
}
