package com.lion.illagerscouts.village;

import com.lion.illagerscouts.IllagerScouts;
import com.lion.illagerscouts.access.ScoutData;
import com.lion.illagerscouts.advancement.Advancements;
import com.lion.illagerscouts.config.IllagerScoutsConfig;
import com.lion.illagerscouts.state.ScoutForecastState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.StructureTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.PatrollingMonster;
import net.minecraft.world.entity.monster.illager.Pillager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

public final class ForecastService {
    private static final TagKey<Structure> SCOUT_MAP_TARGET =
            TagKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath(IllagerScouts.MOD_ID, "scout_map_target"));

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

    private static final Map<ServerLevel, Long> LAST_WORLD_TICK_TIME = new WeakHashMap<>();

    private ForecastService() {}

    public enum Result {
        CREATED, NO_VILLAGE, ALREADY_FORECAST, NO_LOOKOUT, SPAWN_FAILED
    }

    public static Result createForecast(ServerLevel world, BlockPos pos, RandomSource random) {
        if (world.dimension() != Level.OVERWORLD) {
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

        Pillager scout = spawnScout(world, post, bell);

        if (scout == null) {
            return Result.SPAWN_FAILED;
        }

        long due = world.getGameTime() + (long) IllagerScoutsConfig.get().leadDays * 24000L;
        state.put(bellKey, new ScoutForecastState.Forecast(due, scout.getUUID(), post.asLong(), null));
        announceOmen(world, bell, post);
        return Result.CREATED;
    }

    /// Carpet's `/tick freeze` still fires the world tick event; skip it when time has not moved.
    public static void onEndWorldTick(ServerLevel world) {
        if (world.dimension() != Level.OVERWORLD) {
            return;
        }

        long now = world.getGameTime();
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
        if (!(entity instanceof Pillager scout) || ((ScoutData) scout).illagerScouts$getBell() == null) {
            return;
        }

        if (!(entity.level() instanceof ServerLevel world)) {
            return;
        }

        Entity attacker = damageSource.getEntity();
        ServerPlayer killer = attacker instanceof ServerPlayer player && !player.isSpectator() ? player : null;
        handleScoutDeath(world, scout, killer);
    }

    public static void tickForecasts(ServerLevel world) {
        ScoutForecastState state = ScoutForecastState.get(world);
        long now = world.getGameTime();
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
            ServerLevel world,
            long bellKey,
            ScoutForecastState.Forecast forecast,
            ScoutForecastState state
    ) {
        BlockPos bell = BlockPos.of(bellKey);
        BlockPos post = BlockPos.of(forecast.scoutPost());
        Entity scout = world.getEntity(forecast.scoutUuid());

        if (!spawnPatrolGroup(world, bell, post, scout)) {
            return false;
        }

        removeScoutEntity(world, forecast.scoutUuid());
        state.remove(bellKey);
        return true;
    }

    public static void handleScoutDeath(ServerLevel world, Pillager scout, ServerPlayer killer) {
        ScoutForecastState state = ScoutForecastState.get(world);
        ScoutForecastState.Forecast forecast = state.findByScoutUuid(scout.getUUID());
        state.removeForScout(scout.getUUID());

        if (killer != null) {
            dropScoutMap(world, scout, killer, forecast != null ? forecast.mapTarget() : null);
        }
    }

    private static boolean hasForecastInVillage(ServerLevel world, ScoutForecastState state, BlockPos bell) {
        StructureStart village = villageAt(world, bell);

        if (!village.isValid()) {
            return false;
        }

        for (Long key : state.snapshot().keySet()) {
            if (hasPieceAt(world, village, BlockPos.of(key))) {
                return true;
            }
        }
        return false;
    }

    private static StructureStart villageAt(ServerLevel world, BlockPos pos) {
        if (!isReady(world, pos)) {
            return StructureStart.INVALID_START;
        }

        return world.structureManager().getStructureWithPieceAt(pos, StructureTags.VILLAGE);
    }

    private static boolean hasPieceAt(ServerLevel world, StructureStart village, BlockPos pos) {
        return village.isValid() && world.structureManager().structureHasPieceAt(pos, village);
    }

    /// Reads bells from loaded chunks only. The search never waits for a chunk.
    private static BlockPos findNearestBell(ServerLevel world, BlockPos pos, int radius) {
        double maxSq = (double) radius * radius;
        BlockPos nearest = null;
        double nearestSq = Double.MAX_VALUE;
        for (ChunkPos chunk : (Iterable<ChunkPos>) ChunkPos.rangeClosed(ChunkPos.containing(pos), Math.floorDiv(radius, 16) + 1)::iterator) {
            if (world.getChunkSource().getChunkNow(chunk.x(), chunk.z()) == null) {
                continue;
            }

            for (PoiRecord poi : (Iterable<PoiRecord>) world.getPoiManager().getInChunk(
                    entry -> entry.is(PoiTypes.MEETING),
                    chunk,
                    PoiManager.Occupancy.ANY
            )::iterator) {
                double distanceSq = poi.getPos().distSqr(pos);

                if (distanceSq <= maxSq && distanceSq < nearestSq) {
                    nearest = poi.getPos();
                    nearestSq = distanceSq;
                }
            }
        }
        return nearest;
    }

    private static boolean isReady(ServerLevel world, BlockPos pos) {
        return world.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }

    private static BlockPos findScoutPost(ServerLevel world, BlockPos bell, RandomSource random) {
        return findPostAround(world, bell, bell, POST_MIN_RADIUS, POST_MAX_RADIUS, random);
    }

    private static BlockPos findPostNearOldPost(
            ServerLevel world,
            BlockPos bell,
            BlockPos oldPost,
            RandomSource random
    ) {
        return findPostAround(world, bell, oldPost, 0, RETURN_POST_MAX_RADIUS, random);
    }

    private static BlockPos findPostAround(
            ServerLevel world,
            BlockPos bell,
            BlockPos center,
            int minRadius,
            int maxRadius,
            RandomSource random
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

            BlockPos top = world.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            double bellDistance = Math.sqrt(top.distToLowCornerSqr(bell.getX(), top.getY(), bell.getZ()));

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

    private static boolean hasVillageGolemNear(ServerLevel world, StructureStart village, BlockPos pos) {
        AABB box = new AABB(pos).inflate(GOLEM_POST_CLEARANCE);
        boolean knownVillage = village.isValid();
        return !world.getEntitiesOfClass(IronGolem.class, box, golem -> !knownVillage || hasPieceAt(world, village, golem.blockPosition()))
                .isEmpty();
    }

    private static boolean isInsideVillage(StructureStart village, BlockPos pos) {
        if (!village.isValid()) {
            return false;
        }

        for (StructurePiece piece : village.getPieces()) {
            BoundingBox box = piece.getBoundingBox();

            if (pos.getX() >= box.minX() && pos.getX() <= box.maxX()
                    && pos.getZ() >= box.minZ() && pos.getZ() <= box.maxZ()) {
                return true;
            }
        }
        return false;
    }

    private static boolean isGoodLookout(ServerLevel world, BlockPos top) {
        BlockPos ground = top.below();
        BlockState groundState = world.getBlockState(ground);

        if (!groundState.getFluidState().isEmpty()) {
            return false;
        }

        if (!groundState.isFaceSturdy(world, ground, Direction.UP)) {
            return false;
        }

        return world.canSeeSky(top);
    }

    private static Pillager spawnScout(ServerLevel world, BlockPos post, BlockPos bell) {
        Pillager scout = EntityTypes.PILLAGER.create(world, EntitySpawnReason.PATROL);

        if (scout == null) {
            return null;
        }

        scout.snapTo(post, 0.0F, 0.0F);
        scout.finalizeSpawn(world, world.getCurrentDifficultyAt(post), EntitySpawnReason.PATROL, null);
        scout.setPatrolLeader(false);
        scout.setCanJoinRaid(false);
        scout.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.SPYGLASS));
        scout.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        scout.setPersistenceRequired();
        scout.setCustomName(Component.translatableWithFallback("illager_scouts.entity.scout.name", "Illager Scout"));
        ScoutData data = (ScoutData) scout;
        data.illagerScouts$setBell(bell);
        data.illagerScouts$setPost(post);
        world.addFreshEntityWithPassengers(scout);
        return scout;
    }

    private static BlockPos findLeaderSpot(ServerLevel world, BlockPos bell, BlockPos post, RandomSource random) {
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

            BlockPos candidate = world.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);

            if (canSpawnPillagerAt(world, candidate, random)) {
                return candidate;
            }
        }
        return null;
    }

    private static BlockPos findPatrolLeaderSpot(
            ServerLevel world,
            BlockPos bell,
            BlockPos post,
            @Nullable Entity scout,
            RandomSource random
    ) {
        if (scout != null) {
            BlockPos scoutPos = scout.blockPosition();

            if (canSpawnPillagerAt(world, scoutPos, random)) {
                return scoutPos;
            }
        }

        if (canSpawnPillagerAt(world, post, random)) {
            return post;
        }

        return findLeaderSpot(world, bell, post, random);
    }

    private static boolean spawnPatrolGroup(ServerLevel world, BlockPos bell, BlockPos post, @Nullable Entity scout) {
        RandomSource random = world.getRandom();
        BlockPos leaderSpot = findPatrolLeaderSpot(world, bell, post, scout, random);

        if (leaderSpot == null) {
            return false;
        }

        if (!world.hasNearbyAlivePlayer(bell.getX() + 0.5, bell.getY() + 0.5, bell.getZ() + 0.5, PATROL_PLAYER_RANGE)) {
            return false;
        }

        IllagerScoutsConfig config = IllagerScoutsConfig.get();
        int baseCount = (int) Math.ceil(world.getCurrentDifficultyAt(leaderSpot).getEffectiveDifficulty()) + 1;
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

            EntityType<? extends PatrollingMonster> type = EntityTypes.PILLAGER;

            if (i >= baseCount + extraCount) {
                type = EntityTypes.VINDICATOR;
            } else if (i >= baseCount) {
                if (hard && random.nextDouble() < config.evokerChanceHard) {
                    type = EntityTypes.EVOKER;
                } else if (random.nextDouble() < EXTRA_MEMBER_VINDICATOR_CHANCE) {
                    type = EntityTypes.VINDICATOR;
                }
            }

            PatrollingMonster member = type.create(world, EntitySpawnReason.PATROL);

            if (member == null) {
                continue;
            }

            if (i == 0) {
                member.setPatrolLeader(true);
            }

            member.snapTo(spawnPos, 0.0F, 0.0F);
            member.finalizeSpawn(world, world.getCurrentDifficultyAt(spawnPos), EntitySpawnReason.PATROL, null);
            member.setPatrolTarget(bell);
            world.addFreshEntityWithPassengers(member);
        }
        return true;
    }

    @Nullable
    private static BlockPos findMemberSpot(ServerLevel world, BlockPos base, RandomSource random) {
        for (int attempt = 0; attempt < MEMBER_SPOT_ATTEMPTS; attempt++) {
            int x = base.getX() + random.nextInt(MEMBER_SPOT_SPREAD) - random.nextInt(MEMBER_SPOT_SPREAD);
            int z = base.getZ() + random.nextInt(MEMBER_SPOT_SPREAD) - random.nextInt(MEMBER_SPOT_SPREAD);
            BlockPos column = new BlockPos(x, base.getY(), z);

            if (!isReady(world, column)) {
                continue;
            }

            BlockPos candidate = world.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);

            if (canSpawnPillagerAt(world, candidate, random)) {
                return candidate;
            }
        }
        return null;
    }

    private static boolean canSpawnPillagerAt(ServerLevel world, BlockPos pos, RandomSource random) {
        if (!isReady(world, pos)) {
            return false;
        }

        BlockState state = world.getBlockState(pos);
        return NaturalSpawner.isValidEmptySpawnBlock(world, pos, state, state.getFluidState(), EntityTypes.PILLAGER)
                && PatrollingMonster.checkPatrollingMonsterSpawnRules(EntityTypes.PILLAGER, world, EntitySpawnReason.PATROL, pos, random);
    }

    public static void removeIfOrphaned(ServerLevel world, Pillager scout, BlockPos bell) {
        ScoutForecastState.Forecast forecast = ScoutForecastState.get(world).get(bell.asLong());

        if (forecast != null && forecast.scoutUuid().equals(scout.getUUID())) {
            return;
        }

        discardScout(world, scout);
    }

    public static void handleFleeEnded(ServerLevel world, Pillager scout) {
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
                ? findPostNearOldPost(world, bell, post, world.getRandom())
                : findScoutPost(world, bell, world.getRandom());

        if (newPost != null) {
            data.illagerScouts$setPost(newPost);
            data.illagerScouts$setReturnCooldownUntil(0L);
        } else {
            data.illagerScouts$setReturnCooldownUntil(world.getGameTime() + FLEE_COOLDOWN_TICKS);
        }
    }

    private static void removeScoutEntity(ServerLevel world, UUID scoutUuid) {
        Entity entity = world.getEntity(scoutUuid);

        if (entity != null) {
            discardScout(world, entity);
        }
    }

    private static void discardScout(ServerLevel world, Entity entity) {
        world.sendParticles(ParticleTypes.POOF, entity.getX(), entity.getY() + 1.0, entity.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
        entity.discard();
    }

    private static void dropScoutMap(ServerLevel world, Pillager scout, ServerPlayer killer, @Nullable Long mapTarget) {
        BlockPos pos = scout.blockPosition();
        BlockPos target = mapTarget != null ? BlockPos.of(mapTarget) : world.findNearestMapStructure(SCOUT_MAP_TARGET, pos, 50, false);

        if (target == null) {
            return;
        }

        ItemStack map = MapItem.create(world, target.getX(), target.getZ(), (byte) 2, true, true);
        MapItem.renderBiomePreviewMap(world, map);
        MapItemSavedData.addTargetDecoration(map, target, "+", MapDecorationTypes.RED_X);
        map.set(DataComponents.CUSTOM_NAME, Component.translatableWithFallback("illager_scouts.item.scouts_map.name", "Scout's Map"));
        world.addFreshEntity(new ItemEntity(world, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, map));
        Advancements.grant(killer, "shoot_the_messenger");
    }

    public static Long nearestForecastBell(ServerLevel world, BlockPos pos) {
        Long nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (Long bellKey : ScoutForecastState.get(world).snapshot().keySet()) {
            double distance = BlockPos.of(bellKey).distSqr(pos);

            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = bellKey;
            }
        }
        return nearest;
    }

    private static void announceOmen(ServerLevel world, BlockPos bell, BlockPos post) {
        String directionKey = compassDirectionKey(bell, post);
        Component direction = Component.translatableWithFallback("illager_scouts.direction." + directionKey, directionKey);
        Component message = Component.translatableWithFallback(
                "illager_scouts.omen.message",
                "Something glints on the hill to the %s ...",
                direction
        ).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
        StructureStart village = villageAt(world, bell);
        for (ServerPlayer player : world.players()) {
            boolean inVillage = village.isValid() && village.getBoundingBox().isInside(player.blockPosition());

            if (inVillage
                    || player.distanceToSqr(bell.getX() + 0.5, bell.getY() + 0.5, bell.getZ() + 0.5) <= OMEN_RADIUS * OMEN_RADIUS) {
                player.sendSystemMessage(message);
            }
        }
    }

    private static String compassDirectionKey(BlockPos bell, BlockPos post) {
        double dx = post.getX() - bell.getX();
        double dz = post.getZ() - bell.getZ();
        double bearing = Math.toDegrees(Mth.atan2(dx, -dz));

        if (bearing < 0.0) {
            bearing += 360.0;
        }

        int index = (int) Math.round(bearing / 45.0) % COMPASS_KEYS.length;
        return COMPASS_KEYS[index];
    }
}
