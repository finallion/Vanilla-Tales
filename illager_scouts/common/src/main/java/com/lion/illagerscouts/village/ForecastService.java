package com.lion.illagerscouts.village;

import com.lion.illagerscouts.IllagerScouts;
import com.lion.illagerscouts.access.ScoutData;
import com.lion.illagerscouts.advancement.Advancements;
import com.lion.illagerscouts.config.IllagerScoutsConfig;
import com.lion.illagerscouts.state.ScoutForecastState;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.mob.PatrolEntity;
import net.minecraft.entity.mob.PillagerEntity;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.item.FilledMapItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.map.MapDecorationTypes;
import net.minecraft.item.map.MapState;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.StructureTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructureStart;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Difficulty;
import net.minecraft.world.Heightmap;
import net.minecraft.world.SpawnHelper;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.poi.PointOfInterest;
import net.minecraft.world.poi.PointOfInterestStorage;
import net.minecraft.world.poi.PointOfInterestTypes;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

public final class ForecastService {
    private static final TagKey<Structure> SCOUT_MAP_TARGET =
            TagKey.of(RegistryKeys.STRUCTURE, Identifier.of(IllagerScouts.MOD_ID, "scout_map_target"));

    private static final int RING_SAMPLES = 24;
    private static final int POST_MIN_RADIUS = 40;
    private static final int POST_MAX_RADIUS = 96;
    private static final int GOLEM_POST_CLEARANCE = 24;
    private static final int RETURN_POST_MAX_RADIUS = 24;
    private static final int LEADER_CANDIDATES = 10;
    private static final int LEADER_MIN_DISTANCE = 40;
    private static final int LEADER_MAX_DISTANCE = 56;
    private static final double LEADER_ANGLE_SPREAD_DEGREES = 45.0;
    private static final double PATROL_PLAYER_RANGE = 128.0;
    private static final long EXPIRE_AFTER_TICKS = 5L * 24000L;
    private static final int WORLD_TICK_INTERVAL = 20;
    private static final long FLEE_COOLDOWN_TICKS = 60L * 20L;
    private static final double EXTRA_MEMBER_VINDICATOR_CHANCE = 0.5;
    private static final int MEMBER_SPOT_ATTEMPTS = 5;
    private static final int MEMBER_SPOT_SPREAD = 5;
    private static final double OMEN_RADIUS = 128.0;
    private static final String[] COMPASS_KEYS = {
            "north", "northeast", "east", "southeast", "south", "southwest", "west", "northwest"
    };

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

        if (state.has(bellKey) || hasForecastInVillage(world, state, bell)) {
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
        state.put(bellKey, new ScoutForecastState.Forecast(due, scout.getUuid(), post.asLong(), null));
        announceOmen(world, bell, post);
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

        if (!(entity.getEntityWorld() instanceof ServerWorld world)) {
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

    public static boolean triggerPatrol(
            ServerWorld world,
            long bellKey,
            ScoutForecastState.Forecast forecast,
            ScoutForecastState state
    ) {
        BlockPos bell = BlockPos.fromLong(bellKey);
        BlockPos post = BlockPos.fromLong(forecast.scoutPost());
        Entity scout = world.getEntity(forecast.scoutUuid());

        if (!spawnPatrolGroup(world, bell, post, scout)) {
            return false;
        }

        removeScoutEntity(world, forecast.scoutUuid());
        state.remove(bellKey);
        return true;
    }

    public static void handleScoutDeath(ServerWorld world, PillagerEntity scout, ServerPlayerEntity killer) {
        ScoutForecastState state = ScoutForecastState.get(world);
        ScoutForecastState.Forecast forecast = state.findByScoutUuid(scout.getUuid());
        state.removeForScout(scout.getUuid());

        if (killer != null) {
            dropScoutMap(world, scout, killer, forecast != null ? forecast.mapTarget() : null);
        }
    }

    private static boolean hasForecastInVillage(ServerWorld world, ScoutForecastState state, BlockPos bell) {
        StructureStart village = villageAt(world, bell);

        if (!village.hasChildren()) {
            return false;
        }

        for (Long key : state.snapshot().keySet()) {
            if (hasPieceAt(world, village, BlockPos.fromLong(key))) {
                return true;
            }
        }
        return false;
    }

    private static StructureStart villageAt(ServerWorld world, BlockPos pos) {
        if (!isReady(world, pos)) {
            return StructureStart.DEFAULT;
        }

        return world.getStructureAccessor().getStructureContaining(pos, StructureTags.VILLAGE);
    }

    private static boolean hasPieceAt(ServerWorld world, StructureStart village, BlockPos pos) {
        return village.hasChildren() && world.getStructureAccessor().structureContains(pos, village);
    }

    /// Reads bells from loaded chunks only. The search never waits for a chunk.
    private static BlockPos findNearestBell(ServerWorld world, BlockPos pos, int radius) {
        double maxSq = (double) radius * radius;
        BlockPos nearest = null;
        double nearestSq = Double.MAX_VALUE;
        for (ChunkPos chunk : (Iterable<ChunkPos>) ChunkPos.stream(new ChunkPos(pos), Math.floorDiv(radius, 16) + 1)::iterator) {
            if (world.getChunkManager().getWorldChunk(chunk.x, chunk.z) == null) {
                continue;
            }

            for (PointOfInterest poi : (Iterable<PointOfInterest>) world.getPointOfInterestStorage().getInChunk(
                    entry -> entry.matchesKey(PointOfInterestTypes.MEETING),
                    chunk,
                    PointOfInterestStorage.OccupationStatus.ANY
            )::iterator) {
                double distanceSq = poi.getPos().getSquaredDistance(pos);

                if (distanceSq <= maxSq && distanceSq < nearestSq) {
                    nearest = poi.getPos();
                    nearestSq = distanceSq;
                }
            }
        }
        return nearest;
    }

    private static boolean isReady(ServerWorld world, BlockPos pos) {
        return world.getChunkManager().getWorldChunk(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }

    private static BlockPos findScoutPost(ServerWorld world, BlockPos bell, Random random) {
        return findPostAround(world, bell, bell, POST_MIN_RADIUS, POST_MAX_RADIUS, random);
    }

    private static BlockPos findPostNearOldPost(ServerWorld world, BlockPos bell, BlockPos oldPost, Random random) {
        return findPostAround(world, bell, oldPost, 0, RETURN_POST_MAX_RADIUS, random);
    }

    private static BlockPos findPostAround(
            ServerWorld world,
            BlockPos bell,
            BlockPos center,
            int minRadius,
            int maxRadius,
            Random random
    ) {
        StructureStart village = villageAt(world, bell);
        BlockPos best = null;
        int bestHeight = Integer.MIN_VALUE;
        for (int i = 0; i < RING_SAMPLES; i++) {
            double angle = i * (2.0 * Math.PI / RING_SAMPLES);
            int radius = minRadius + random.nextInt(maxRadius - minRadius + 1);
            int x = center.getX() + (int) Math.round(Math.cos(angle) * radius);
            int z = center.getZ() + (int) Math.round(Math.sin(angle) * radius);
            BlockPos column = new BlockPos(x, center.getY(), z);

            if (!isReady(world, column)) {
                continue;
            }

            BlockPos top = world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, column);
            double bellDistance = Math.sqrt(top.getSquaredDistance(bell.getX(), top.getY(), bell.getZ()));

            if (bellDistance < POST_MIN_RADIUS || bellDistance > POST_MAX_RADIUS) {
                continue;
            }

            if (top.getY() > bestHeight && isGoodLookout(world, top) && !isInsideVillage(village, top) && !hasVillageGolemNear(world, village, top)) {
                bestHeight = top.getY();
                best = top;
            }
        }
        return best;
    }

    private static boolean hasVillageGolemNear(ServerWorld world, StructureStart village, BlockPos pos) {
        Box box = new Box(pos).expand(GOLEM_POST_CLEARANCE);
        boolean knownVillage = village.hasChildren();
        return !world.getEntitiesByClass(IronGolemEntity.class, box, golem -> !knownVillage || hasPieceAt(world, village, golem.getBlockPos()))
                .isEmpty();
    }

    private static boolean isInsideVillage(StructureStart village, BlockPos pos) {
        if (!village.hasChildren()) {
            return false;
        }

        for (StructurePiece piece : village.getChildren()) {
            BlockBox box = piece.getBoundingBox();

            if (pos.getX() >= box.getMinX() && pos.getX() <= box.getMaxX()
                    && pos.getZ() >= box.getMinZ() && pos.getZ() <= box.getMaxZ()) {
                return true;
            }
        }
        return false;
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
        PillagerEntity scout = EntityType.PILLAGER.create(world, SpawnReason.PATROL);

        if (scout == null) {
            return null;
        }

        scout.refreshPositionAndAngles(post, 0.0F, 0.0F);
        scout.initialize(world, world.getLocalDifficulty(post), SpawnReason.PATROL, null);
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

            if (!isReady(world, column)) {
                continue;
            }

            BlockPos candidate = world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, column);

            if (canSpawnPillagerAt(world, candidate, random)) {
                return candidate;
            }
        }
        return null;
    }

    private static BlockPos findPatrolLeaderSpot(
            ServerWorld world,
            BlockPos bell,
            BlockPos post,
            @Nullable Entity scout,
            Random random
    ) {
        if (scout != null) {
            BlockPos scoutPos = scout.getBlockPos();

            if (canSpawnPillagerAt(world, scoutPos, random)) {
                return scoutPos;
            }
        }

        if (canSpawnPillagerAt(world, post, random)) {
            return post;
        }

        return findLeaderSpot(world, bell, post, random);
    }

    private static boolean spawnPatrolGroup(ServerWorld world, BlockPos bell, BlockPos post, @Nullable Entity scout) {
        Random random = world.random;
        BlockPos leaderSpot = findPatrolLeaderSpot(world, bell, post, scout, random);

        if (leaderSpot == null) {
            return false;
        }

        if (!world.isPlayerInRange(bell.getX() + 0.5, bell.getY() + 0.5, bell.getZ() + 0.5, PATROL_PLAYER_RANGE)) {
            return false;
        }

        IllagerScoutsConfig config = IllagerScoutsConfig.get();
        int baseCount = (int) Math.ceil(world.getLocalDifficulty(leaderSpot).getLocalDifficulty()) + 1;
        int extraCount = config.extraPatrolMembersMin
                + random.nextInt(config.extraPatrolMembersMax - config.extraPatrolMembersMin + 1);
        boolean hard = world.getDifficulty() == Difficulty.HARD;
        int vindicatorCount = config.vindicators + (hard && config.vindicators > 0 ? 1 : 0);
        int count = baseCount + extraCount + vindicatorCount;
        BlockPos cursor = leaderSpot;
        for (int i = 0; i < count; i++) {
            BlockPos spawnPos = leaderSpot;

            if (i > 0) {
                BlockPos found = findMemberSpot(world, cursor, random);

                if (found == null) {
                    continue;
                }

                cursor = found;
                spawnPos = found;
            }

            EntityType<? extends PatrolEntity> type = EntityType.PILLAGER;

            if (i >= baseCount + extraCount) {
                type = EntityType.VINDICATOR;
            } else if (i >= baseCount) {
                if (hard && random.nextDouble() < config.evokerChanceHard) {
                    type = EntityType.EVOKER;
                } else if (random.nextDouble() < EXTRA_MEMBER_VINDICATOR_CHANCE) {
                    type = EntityType.VINDICATOR;
                }
            }

            PatrolEntity member = type.create(world, SpawnReason.PATROL);

            if (member == null) {
                continue;
            }

            if (i == 0) {
                member.setPatrolLeader(true);
            }

            member.refreshPositionAndAngles(spawnPos, 0.0F, 0.0F);
            member.initialize(world, world.getLocalDifficulty(spawnPos), SpawnReason.PATROL, null);
            member.setPatrolTarget(bell);
            world.spawnEntityAndPassengers(member);
        }
        return true;
    }

    @Nullable
    private static BlockPos findMemberSpot(ServerWorld world, BlockPos base, Random random) {
        for (int attempt = 0; attempt < MEMBER_SPOT_ATTEMPTS; attempt++) {
            int x = base.getX() + random.nextInt(MEMBER_SPOT_SPREAD) - random.nextInt(MEMBER_SPOT_SPREAD);
            int z = base.getZ() + random.nextInt(MEMBER_SPOT_SPREAD) - random.nextInt(MEMBER_SPOT_SPREAD);
            BlockPos column = new BlockPos(x, base.getY(), z);

            if (!isReady(world, column)) {
                continue;
            }

            BlockPos candidate = world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, column);

            if (canSpawnPillagerAt(world, candidate, random)) {
                return candidate;
            }
        }
        return null;
    }

    private static boolean canSpawnPillagerAt(ServerWorld world, BlockPos pos, Random random) {
        if (!isReady(world, pos)) {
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

    public static void handleFleeEnded(ServerWorld world, PillagerEntity scout) {
        ScoutData data = (ScoutData) scout;
        BlockPos bell = data.illagerScouts$getBell();

        if (bell == null) {
            return;
        }

        BlockPos post = data.illagerScouts$getPost();

        if (post != null && !hasVillageGolemNear(world, villageAt(world, bell), post)) {
            data.illagerScouts$setReturnCooldownUntil(0L);
            return;
        }

        BlockPos newPost = post != null
                ? findPostNearOldPost(world, bell, post, world.random)
                : findScoutPost(world, bell, world.random);

        if (newPost != null) {
            data.illagerScouts$setPost(newPost);
            data.illagerScouts$setReturnCooldownUntil(0L);
        } else {
            data.illagerScouts$setReturnCooldownUntil(world.getTime() + FLEE_COOLDOWN_TICKS);
        }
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

    private static void dropScoutMap(
            ServerWorld world,
            PillagerEntity scout,
            ServerPlayerEntity killer,
            @Nullable Long mapTarget
    ) {
        BlockPos pos = scout.getBlockPos();
        BlockPos target = mapTarget != null ? BlockPos.fromLong(mapTarget) : world.locateStructure(SCOUT_MAP_TARGET, pos, 50, false);

        if (target == null) {
            return;
        }

        ItemStack map = FilledMapItem.createMap(world, target.getX(), target.getZ(), (byte) 2, true, true);
        FilledMapItem.fillExplorationMap(world, map);
        MapState.addDecorationsNbt(map, target, "+", MapDecorationTypes.RED_X);
        map.set(DataComponentTypes.CUSTOM_NAME, Text.translatableWithFallback("illager_scouts.item.scouts_map.name", "Scout's Map"));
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

    private static void announceOmen(ServerWorld world, BlockPos bell, BlockPos post) {
        String directionKey = compassDirectionKey(bell, post);
        Text direction = Text.translatableWithFallback("illager_scouts.direction." + directionKey, directionKey);
        Text message = Text.translatableWithFallback(
                "illager_scouts.omen.message",
                "Something glints on the hill to the %s ...",
                direction
        ).formatted(Formatting.GRAY, Formatting.ITALIC);
        StructureStart village = villageAt(world, bell);
        for (ServerPlayerEntity player : world.getPlayers()) {
            boolean inVillage = village.hasChildren() && village.getBoundingBox().contains(player.getBlockPos());

            if (inVillage
                    || player.squaredDistanceTo(bell.getX() + 0.5, bell.getY() + 0.5, bell.getZ() + 0.5) <= OMEN_RADIUS * OMEN_RADIUS) {
                player.sendMessage(message);
            }
        }
    }

    private static String compassDirectionKey(BlockPos bell, BlockPos post) {
        double dx = post.getX() - bell.getX();
        double dz = post.getZ() - bell.getZ();
        double bearing = Math.toDegrees(MathHelper.atan2(dx, -dz));

        if (bearing < 0.0) {
            bearing += 360.0;
        }

        int index = (int) Math.round(bearing / 45.0) % COMPASS_KEYS.length;
        return COMPASS_KEYS[index];
    }
}
