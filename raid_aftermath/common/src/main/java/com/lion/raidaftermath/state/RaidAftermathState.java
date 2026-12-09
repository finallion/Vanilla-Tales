package com.lion.raidaftermath.state;

import com.lion.raidaftermath.RaidAftermath;
import com.lion.raidaftermath.advancement.Advancements;
import com.lion.raidaftermath.config.RaidAftermathConfig;
import com.lion.raidaftermath.recording.BlockStates;
import com.lion.raidaftermath.recording.TwoBlockStates;
import com.lion.raidaftermath.util.DataFix;
import com.lion.raidaftermath.village.VillageLookup;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.datafixer.TypeReferences;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.brain.Activity;
import net.minecraft.entity.ai.brain.BlockPosLookTarget;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.ai.brain.task.TargetUtil;
import net.minecraft.entity.ai.pathing.LandPathNodeMaker;
import net.minecraft.entity.ai.pathing.Path;
import net.minecraft.entity.ai.pathing.PathNodeType;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtOps;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.predicate.entity.EntityPredicates;
import net.minecraft.registry.RegistryEntryLookup;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryOps;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.village.VillagerProfession;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateType;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

public class RaidAftermathState extends PersistentState {
    public static final String NAME = "raid_aftermath";
    private static final int TICK_INTERVAL = 10;
    private static final int GIVE_UP_TICKS = 600;
    private static final long GIVE_UP_COOLDOWN_TICKS = 1200L;
    private static final long CHEST_MISS_COOLDOWN = 24000L;
    private static final double ADVANCEMENT_RANGE = 64.0;
    private static final String GOOD_AS_NEW_ADVANCEMENT = "good_as_new";
    private static final int STAND_SEARCH_HORIZONTAL = 2;
    /// Largest squared column offset from which a worker reaches the target.
    private static final int STAND_SPOT_REACH_SQ = 5;
    /// A villager this close to the block center overlaps no neighbor block.
    private static final double CENTER_TOLERANCE_SQ = 0.2 * 0.2;
    private static final int MAX_PATH_ATTEMPTS = 3;
    private static final int STAND_SEARCH_DOWN = 5;
    private static final int STAND_SEARCH_UP = 5;
    /// Vanilla behaviors of these activities move the villager; a repair job never holds it then.
    private static final List<Activity> YIELDING_ACTIVITIES =
        List.of(Activity.PANIC, Activity.HIDE, Activity.REST, Activity.RAID, Activity.PRE_RAID);
    private static final int MAX_RECORDS_PER_VILLAGE = 1024;
    private static final long CAN_PLACE_AT_TIMEOUT_TICKS = 24000L;
    private static final int STACKED_HOLE_CHECK_RANGE = 4;
    private static final SoundEvent[] WORK_SOUNDS = {
        SoundEvents.ENTITY_VILLAGER_WORK_TOOLSMITH, SoundEvents.ENTITY_VILLAGER_WORK_MASON, SoundEvents.ENTITY_VILLAGER_WORK_WEAPONSMITH
    };
    private static final long TICKS_PER_DAY = 24000L;
    private static final TagKey<VillagerProfession> REPAIRERS =
        TagKey.of(RegistryKeys.VILLAGER_PROFESSION, Identifier.of(RaidAftermath.MOD_ID, "repairers"));

    private static final String DATA_VERSION_KEY = "DataVersion";
    // Files without their own data version were written by Minecraft 1.20.1.
    private static final int DEFAULT_DATA_VERSION = 3465;

    private static final Codec<RaidAftermathState> REGISTRY_CODEC = new Codec<>() {
        @Override
        public <T> DataResult<Pair<RaidAftermathState, T>> decode(DynamicOps<T> ops, T input) {
            if (!(ops instanceof RegistryOps<T> registryOps)) {
                return DataResult.error(() -> "Registry ops required");
            }

            if (!(ops.convertTo(NbtOps.INSTANCE, input) instanceof NbtCompound nbt)) {
                return DataResult.error(() -> "Compound expected");
            }

            return DataResult.success(Pair.of(fromNbt(nbt, registryOps.withDelegate(NbtOps.INSTANCE)), input));
        }

        @Override
        public <T> DataResult<T> encode(RaidAftermathState state, DynamicOps<T> ops, T prefix) {
            if (!(ops instanceof RegistryOps<T> registryOps)) {
                return DataResult.error(() -> "Registry ops required");
            }

            return DataResult.success(NbtOps.INSTANCE.convertTo(ops, state.toNbt()));
        }
    };

    private static final PersistentStateType<RaidAftermathState> TYPE = new PersistentStateType<>(
        NAME,
        RaidAftermathState::new,
        REGISTRY_CODEC,
        (DataFixTypes) null
    );

    private final Map<Long, DamageRecord> records = new LinkedHashMap<>();
    private final Map<UUID, WorkerJob> workers = new HashMap<>();
    private final Map<UUID, Long> workerCooldowns = new HashMap<>();
    private final Map<Long, List<BlockPos>> chestCache = new HashMap<>();

    public static RaidAftermathState get(ServerWorld world) {
        return world.getPersistentStateManager().getOrCreate(TYPE);
    }

    public boolean hasOpenRecords() {
        return !records.isEmpty();
    }

    /// False when the position was already open or the village hit its record cap.
    public boolean recordFirst(BlockState state, long villageKey, BlockPos pos, int houseId) {
        long key = pos.asLong();

        if (records.containsKey(key)) {
            return false;
        }

        if (countForVillage(villageKey) >= MAX_RECORDS_PER_VILLAGE) {
            return false;
        }

        records.put(key, newRecord(state, villageKey, pos, houseId));
        markDirty();
        return true;
    }

    public boolean hasRoomFor(long villageKey, BlockPos... positions) {
        int needed = 0;
        for (BlockPos pos : positions) {
            if (!records.containsKey(pos.asLong())) {
                needed++;
            }
        }
        return countForVillage(villageKey) + needed <= MAX_RECORDS_PER_VILLAGE;
    }

    /// True when an open record at this position still targets exactly the given current state.
    public boolean matchesRecordedState(BlockPos pos, BlockState currentState) {
        DamageRecord record = records.get(pos.asLong());
        return record != null && record.state.equals(currentState);
    }

    /// Replaces an open record whose block was rebuilt and got damaged again, so its timers start fresh.
    public void replaceRebuiltRecord(BlockState state, long villageKey, BlockPos pos, int houseId) {
        records.remove(pos.asLong());
        records.put(pos.asLong(), newRecord(state, villageKey, pos, houseId));
        markDirty();
    }

    private static DamageRecord newRecord(BlockState state, long villageKey, BlockPos pos, int houseId) {
        return new DamageRecord(pos.asLong(), BlockStates.resetTransientState(state), villageKey, houseId, 0L, -1L, 0L);
    }

    private int countForVillage(long villageKey) {
        int count = 0;
        for (DamageRecord record : records.values()) {
            if (record.villageKey == villageKey) {
                count++;
            }
        }
        return count;
    }

    public List<DamageRecord> openRecordsFor(long villageKey) {
        List<DamageRecord> result = new ArrayList<>();
        for (DamageRecord record : records.values()) {
            if (record.villageKey == villageKey) {
                result.add(record);
            }
        }
        return result;
    }

    public int houseCountFor(long villageKey) {
        Set<Integer> houses = new HashSet<>();
        for (DamageRecord record : records.values()) {
            if (record.villageKey == villageKey) {
                houses.add(record.houseId);
            }
        }
        return houses.size();
    }

    public void tick(ServerWorld world, RaidAftermathConfig config) {
        workers.entrySet().removeIf(entry -> !records.containsKey(entry.getValue().pos));
        workerCooldowns.values().removeIf(until -> until <= world.getTime());

        if (records.isEmpty()) {
            return;
        }

        advanceUnrepairedTicks(world);
        abandonRecords(config);

        if (records.isEmpty() || !world.isDay()) {
            return;
        }

        Map<Long, List<DamageRecord>> byVillage = new HashMap<>();
        for (DamageRecord record : records.values()) {
            byVillage.computeIfAbsent(record.villageKey, key -> new ArrayList<>()).add(record);
        }
        for (Map.Entry<Long, List<DamageRecord>> entry : byVillage.entrySet()) {
            tickVillage(world, config, entry.getKey(), entry.getValue());
        }
    }

    /// Runs every tick, because vanilla walk tasks set a new walk target as soon as the hold forgets it.
    public void holdWorkers(ServerWorld world) {
        long time = world.getTime();
        for (Map.Entry<UUID, WorkerJob> entry : workers.entrySet()) {
            WorkerJob job = entry.getValue();

            if (job.activeUntilTick <= time) {
                continue;
            }

            if (!(world.getEntity(entry.getKey()) instanceof VillagerEntity villager) || !villager.isAlive()) {
                continue;
            }

            if (hasYieldingActivity(villager)) {
                continue;
            }

            BlockPos standPos = BlockPos.fromLong(job.standPos);

            if (isOverStandPos(villager, standPos)) {
                holdOnStandPos(villager, standPos, BlockPos.fromLong(job.pos));
            }
        }
    }

    /// Only a ticking record's clock moves, so a village the player never revisits waits indefinitely.
    private void advanceUnrepairedTicks(ServerWorld world) {
        boolean changed = false;
        for (DamageRecord record : records.values()) {
            if (world.shouldTickEntityAt(BlockPos.fromLong(record.pos))) {
                record.unrepairedTicks += TICK_INTERVAL;
                changed = true;
            }
        }

        if (changed) {
            markDirty();
        }
    }

    /// Times out a record left unrepaired for abandonAfterDays; the position is forgotten, never dropped.
    private void abandonRecords(RaidAftermathConfig config) {
        long abandonTicks = config.abandonAfterDays * TICKS_PER_DAY;
        boolean changed = records.values().removeIf(record -> record.unrepairedTicks >= abandonTicks);

        if (changed) {
            markDirty();
        }
    }

    /// False only while a partner's chunk is not loaded; the caller must retry later and keep both records.
    private boolean removeRecordAndPair(ServerWorld world, BlockPos pos, DamageRecord record) {
        BlockPos pairedPos = TwoBlockStates.pairedPosition(pos, record.state);

        if (pairedPos != null && records.containsKey(pairedPos.asLong()) && !isLoaded(world, pairedPos)) {
            return false;
        }

        records.remove(pos.asLong());

        if (pairedPos != null) {
            records.remove(pairedPos.asLong());
        }

        markDirty();
        return true;
    }

    private void tickVillage(
            ServerWorld world,
            RaidAftermathConfig config,
            long villageKey,
            List<DamageRecord> villageRecords
    ) {
        BlockPos anyPos = BlockPos.fromLong(villageRecords.get(0).pos);

        if (world.getRaidAt(anyPos) != null) {
            return;
        }

        List<UUID> villageWorkers = new ArrayList<>();
        for (Map.Entry<UUID, WorkerJob> entry : workers.entrySet()) {
            if (entry.getValue().villageKey == villageKey) {
                villageWorkers.add(entry.getKey());
            }
        }

        Set<Long> occupied = new HashSet<>();
        for (UUID uuid : villageWorkers) {
            occupied.add(workers.get(uuid).pos);
        }

        Set<Long> standSpots = new HashSet<>();
        for (UUID uuid : villageWorkers) {
            standSpots.add(workers.get(uuid).standPos);
        }

        List<UUID> finished = new ArrayList<>();
        for (UUID uuid : villageWorkers) {
            WorkerJob job = workers.get(uuid);
            DamageRecord record = records.get(job.pos);

            if (record == null) {
                finished.add(uuid);
                continue;
            }

            Entity entity = world.getEntity(uuid);

            if (entity == null) {
                // A null entity can mean the area is unloaded, not that it died.
                if (isEntitySectionLoaded(world, BlockPos.fromLong(job.pos))) {
                    finished.add(uuid);
                }

                continue;
            }

            if (!(entity instanceof VillagerEntity villager) || !villager.isAlive()) {
                finished.add(uuid);
                continue;
            }

            if (progressWorker(world, config, villager, job, record)) {
                finished.add(uuid);
            }
        }
        for (UUID uuid : finished) {
            WorkerJob job = workers.remove(uuid);

            if (job != null) {
                occupied.remove(job.pos);
                standSpots.remove(job.standPos);
            }
        }

        int activeCount = villageWorkers.size() - finished.size();

        if (activeCount >= config.maxWorkersPerVillage) {
            return;
        }

        Map<Long, TreeSet<Integer>> openYsByColumn = openYsByColumn(villageRecords);
        List<DamageRecord> candidates = new ArrayList<>(villageRecords);
        candidates.removeIf(record -> occupied.contains(record.pos)
            || record.notBeforeTick > world.getTime()
            || !isLoaded(world, BlockPos.fromLong(record.pos))
            || hasOpenRecordBelow(openYsByColumn, BlockPos.fromLong(record.pos)));

        if (candidates.isEmpty()) {
            return;
        }

        List<VillagerEntity> eligible = findEligibleWorkers(world, villageKey, BlockPos.fromLong(candidates.get(0).pos));

        if (eligible.isEmpty()) {
            return;
        }

        Set<Long> recordPositions = recordAndPairedPositions(villageRecords);

        while (activeCount < config.maxWorkersPerVillage && !eligible.isEmpty() && !candidates.isEmpty()) {
            VillagerEntity worker = null;
            DamageRecord candidate = null;
            double bestSq = Double.MAX_VALUE;
            for (VillagerEntity villager : eligible) {
                for (DamageRecord record : candidates) {
                    double distSq = villager.squaredDistanceTo(Vec3d.ofCenter(BlockPos.fromLong(record.pos)));

                    if (distSq <= bestSq) {
                        bestSq = distSq;
                        worker = villager;
                        candidate = record;
                    }
                }
            }

            if (worker == null) {
                break;
            }

            BlockPos pos = BlockPos.fromLong(candidate.pos);
            Set<Long> excludedAndTaken = new HashSet<>(recordPositions);
            excludedAndTaken.addAll(standSpots);
            BlockPos standPos = findStandPos(world, pos, excludedAndTaken, worker);
            candidates.remove(candidate);

            if (standPos == null) {
                // Spots held by other workers free up again, so only a block without any spot pauses.
                if (findStandPos(world, pos, recordPositions, worker) == null) {
                    candidate.notBeforeTick = world.getTime() + GIVE_UP_COOLDOWN_TICKS;
                    markDirty();
                }

                continue;
            }

            eligible.remove(worker);
            standPos = findReachableStandPos(world, worker, pos, standPos, excludedAndTaken);

            if (standPos == null) {
                pause(world, worker, candidate);
                continue;
            }

            standSpots.add(standPos.asLong());
            workers.put(worker.getUuid(), new WorkerJob(villageKey, candidate.pos, standPos.asLong()));
            TargetUtil.walkTowards(worker, standPos, 0.5F, 0);
            activeCount++;
        }
    }

    private List<VillagerEntity> findEligibleWorkers(ServerWorld world, long villageKey, BlockPos anchorPos) {
        StructureStart start = VillageLookup.findStartByKey(world, anchorPos, villageKey).orElse(null);

        if (start == null) {
            return List.of();
        }

        return world.getEntitiesByClass(
                VillagerEntity.class,
                Box.from(start.getBoundingBox()),
                villager -> !villager.isBaby() && !villager.isSleeping() && !villager.hasVehicle()
                && !workers.containsKey(villager.getUuid()) && !hasYieldingActivity(villager)
                && !isOnCooldown(world, villager) && isRepairProfession(villager) && livesIn(start, villager)
        );
    }

    private static boolean hasYieldingActivity(VillagerEntity villager) {
        for (Activity activity : YIELDING_ACTIVITIES) {
            if (villager.getBrain().hasActivity(activity)) {
                return true;
            }
        }
        return false;
    }

    private static boolean livesIn(StructureStart start, VillagerEntity villager) {
        return hasMemoryInPiece(start, villager, MemoryModuleType.HOME)
            || hasMemoryInPiece(start, villager, MemoryModuleType.JOB_SITE)
            || hasMeetingPointInStart(start, villager);
    }

    private static boolean hasMemoryInPiece(
            StructureStart start,
            VillagerEntity villager,
            MemoryModuleType<GlobalPos> type
    ) {
        return villager.getBrain().getOptionalRegisteredMemory(type)
            .filter(memory -> memory.dimension() == villager.getEntityWorld().getRegistryKey())
            .filter(memory -> VillageLookup.pieceIndex(start, memory.pos()).isPresent())
            .isPresent();
    }

    /// The village bell lies in the center piece, so use the whole start box.
    private static boolean hasMeetingPointInStart(StructureStart start, VillagerEntity villager) {
        return villager.getBrain().getOptionalRegisteredMemory(MemoryModuleType.MEETING_POINT)
            .filter(memory -> memory.dimension() == villager.getEntityWorld().getRegistryKey())
            .filter(memory -> start.getBoundingBox().contains(memory.pos()))
            .isPresent();
    }

    private boolean isOnCooldown(ServerWorld world, VillagerEntity villager) {
        Long until = workerCooldowns.get(villager.getUuid());
        return until != null && until > world.getTime();
    }

    private static boolean isRepairProfession(VillagerEntity villager) {
        return villager.getVillagerData().profession().isIn(REPAIRERS);
    }

    private static Map<Long, TreeSet<Integer>> openYsByColumn(List<DamageRecord> villageRecords) {
        Map<Long, TreeSet<Integer>> result = new HashMap<>();
        for (DamageRecord record : villageRecords) {
            BlockPos pos = BlockPos.fromLong(record.pos);
            result.computeIfAbsent(columnKey(pos), key -> new TreeSet<>()).add(pos.getY());
        }
        return result;
    }

    private static long columnKey(BlockPos pos) {
        return BlockPos.asLong(pos.getX(), 0, pos.getZ());
    }

    /// A hole fills bottom-up: a spot waits while a lower spot in its column is still open.
    private static boolean hasOpenRecordBelow(Map<Long, TreeSet<Integer>> openYsByColumn, BlockPos pos) {
        Integer below = openYsByColumn.get(columnKey(pos)).lower(pos.getY());
        return below != null && pos.getY() - below <= STACKED_HOLE_CHECK_RANGE;
    }

    /// Standable position nearest to the villager from which the target is in reach, excluding the given positions.
    @Nullable
    private static BlockPos findStandPos(
            ServerWorld world,
            BlockPos target,
            Set<Long> excluded,
            VillagerEntity villager
    ) {
        BlockPos best = null;
        double bestDistSq = Double.MAX_VALUE;
        double bestVillagerDistSq = Double.MAX_VALUE;
        for (int dy = -STAND_SEARCH_DOWN; dy <= STAND_SEARCH_UP; dy++) {
            for (int dx = -STAND_SEARCH_HORIZONTAL; dx <= STAND_SEARCH_HORIZONTAL; dx++) {
                for (int dz = -STAND_SEARCH_HORIZONTAL; dz <= STAND_SEARCH_HORIZONTAL; dz++) {
                    if (dx * dx + dz * dz > STAND_SPOT_REACH_SQ || (dx == 0 && dy == 0 && dz == 0)) {
                        continue;
                    }

                    BlockPos candidate = target.add(dx, dy, dz);

                    if (excluded.contains(candidate.asLong()) || excluded.contains(candidate.up().asLong())) {
                        continue;
                    }

                    if (!isStandable(world, villager, candidate)) {
                        continue;
                    }

                    double distSq = candidate.getSquaredDistance(Vec3d.ofCenter(target));
                    double villagerDistSq = villager.squaredDistanceTo(Vec3d.ofCenter(candidate));

                    if (villagerDistSq < bestVillagerDistSq || (villagerDistSq == bestVillagerDistSq && distSq < bestDistSq)) {
                        best = candidate;
                        bestDistSq = distSq;
                        bestVillagerDistSq = villagerDistSq;
                    }
                }
            }
        }
        return best;
    }

    /// Tries the next spot when no path leads to one; null when no tried spot is reachable.
    @Nullable
    private static BlockPos findReachableStandPos(
            ServerWorld world,
            VillagerEntity villager,
            BlockPos target,
            BlockPos firstStandPos,
            Set<Long> excluded
    ) {
        Set<Long> tried = new HashSet<>(excluded);
        BlockPos standPos = firstStandPos;
        for (int attempt = 0; attempt < MAX_PATH_ATTEMPTS && standPos != null; attempt++) {
            if (canWalkTo(villager, standPos)) {
                return standPos;
            }

            tried.add(standPos.asLong());
            standPos = findStandPos(world, target, tried, villager);
        }
        return null;
    }

    private static Set<Long> recordAndPairedPositions(List<DamageRecord> villageRecords) {
        Set<Long> positions = new HashSet<>();
        for (DamageRecord record : villageRecords) {
            positions.add(record.pos);
            BlockPos pairedPos = TwoBlockStates.pairedPosition(BlockPos.fromLong(record.pos), record.state);

            if (pairedPos != null) {
                positions.add(pairedPos.asLong());
            }
        }
        return positions;
    }

    private static boolean isStandable(ServerWorld world, VillagerEntity villager, BlockPos pos) {
        if (!isNeighborhoodLoaded(world, pos)) {
            return false;
        }

        if (landNodeType(villager, pos) != PathNodeType.WALKABLE) {
            return false;
        }

        return world.getBlockState(pos.up()).getCollisionShape(world, pos.up()).isEmpty();
    }

    /// The land node type also reads the blocks one step around the position.
    private static boolean isNeighborhoodLoaded(ServerWorld world, BlockPos pos) {
        return isLoaded(world, pos.add(-1, 0, -1)) && isLoaded(world, pos.add(1, 0, -1))
            && isLoaded(world, pos.add(-1, 0, 1)) && isLoaded(world, pos.add(1, 0, 1));
    }

    private static PathNodeType landNodeType(VillagerEntity villager, BlockPos pos) {
        return LandPathNodeMaker.getLandNodeType(villager, pos);
    }

    /// True only when the recorded state has real collision, so a villager may overlap a torch or sign.
    private static boolean blocksStanding(ServerWorld world, VillagerEntity villager, BlockPos pos, BlockState state) {
        return !state.getCollisionShape(world, pos).isEmpty() && isStandingOn(villager, pos);
    }

    private static boolean isStandingOn(VillagerEntity villager, BlockPos pos) {
        return villager.getBoundingBox().intersects(new Box(pos));
    }

    private static SoundEvent workSound(ServerWorld world, BlockState state) {
        int pick = world.getRandom().nextInt(WORK_SOUNDS.length + 1);
        return pick < WORK_SOUNDS.length ? WORK_SOUNDS[pick] : state.getSoundGroup().getHitSound();
    }

    /// Returns true when the job ends, repaired or abandoned.
    private boolean progressWorker(
            ServerWorld world,
            RaidAftermathConfig config,
            VillagerEntity villager,
            WorkerJob job,
            DamageRecord record
    ) {
        BlockPos pos = BlockPos.fromLong(job.pos);

        if (!isLoaded(world, pos) || !workStep(world, villager, job, pos, record.state)) {
            return countIdleTicks(world, villager, job, record);
        }

        job.ticksNearPos += TICK_INTERVAL;

        if (job.ticksNearPos < config.workTicks) {
            return false;
        }

        return finishRepair(world, config, pos, record) || countIdleTicks(world, villager, job, record);
    }

    /// Returns true when the idle time passes the give-up limit and the job pauses.
    private boolean countIdleTicks(ServerWorld world, VillagerEntity villager, WorkerJob job, DamageRecord record) {
        job.idleTicks += TICK_INTERVAL;

        if (job.idleTicks > GIVE_UP_TICKS) {
            pause(world, villager, record);
            return true;
        }

        return false;
    }

    /// False while the villager walks, yields to a vanilla activity or overlaps the target.
    private boolean workStep(
            ServerWorld world,
            VillagerEntity villager,
            WorkerJob job,
            BlockPos pos,
            BlockState state
    ) {
        if (hasYieldingActivity(villager)) {
            return false;
        }

        job.activeUntilTick = world.getTime() + TICK_INTERVAL;
        BlockPos standPos = BlockPos.fromLong(job.standPos);

        if (!isOverStandPos(villager, standPos)) {
            TargetUtil.walkTowards(villager, standPos, 0.5F, 0);
            return false;
        }

        holdOnStandPos(villager, standPos, pos);

        if (overlapsTarget(world, villager, pos, state)) {
            return false;
        }

        world.spawnParticles(
                new BlockStateParticleEffect(ParticleTypes.BLOCK, state),
                pos.getX() + 0.5,
                pos.getY() + 0.5,
                pos.getZ() + 0.5,
                6,
                0.3,
                0.3,
                0.3,
                0.0
        );
        villager.swingHand(Hand.MAIN_HAND);
        world.playSound(null, pos, workSound(world, state), SoundCategory.BLOCKS, 0.4F, 0.85F + world.getRandom().nextFloat() * 0.3F);
        return true;
    }

    private boolean overlapsTarget(ServerWorld world, VillagerEntity villager, BlockPos pos, BlockState state) {
        BlockPos pairedPos = TwoBlockStates.pairedPosition(pos, state);
        BlockState pairedState = pairedStateFor(pairedPos, state);
        return blocksStanding(world, villager, pos, state)
            || (pairedState != null && blocksStanding(world, villager, pairedPos, pairedState));
    }

    /// Brain walking stops up to half a block off the stand spot; the move control centers the villager.
    private static void holdOnStandPos(VillagerEntity villager, BlockPos standPos, BlockPos target) {
        villager.getBrain().forget(MemoryModuleType.WALK_TARGET);
        villager.getNavigation().stop();
        double dx = standPos.getX() + 0.5 - villager.getX();
        double dz = standPos.getZ() + 0.5 - villager.getZ();

        if (dx * dx + dz * dz > CENTER_TOLERANCE_SQ) {
            villager.getMoveControl().moveTo(standPos.getX() + 0.5, villager.getY(), standPos.getZ() + 0.5, 0.5);
        }

        villager.getBrain().remember(MemoryModuleType.LOOK_TARGET, new BlockPosLookTarget(target));
    }

    /// Column test as in vanilla path following; on a path block or slab the feet are below the stand spot.
    private static boolean isOverStandPos(VillagerEntity villager, BlockPos standPos) {
        return villager.getBlockX() == standPos.getX()
            && villager.getBlockZ() == standPos.getZ()
            && Math.abs(villager.getY() - standPos.getY()) < 1.0;
    }

    /// A null path means the villager is not on the ground yet; the give-up timer still applies then.
    private static boolean canWalkTo(VillagerEntity villager, BlockPos standPos) {
        Path path = villager.getNavigation().findPathTo(standPos, 0);
        return path == null || path.reachesTarget();
    }

    private void pause(ServerWorld world, VillagerEntity villager, DamageRecord record) {
        record.notBeforeTick = world.getTime() + GIVE_UP_COOLDOWN_TICKS;
        workerCooldowns.put(villager.getUuid(), world.getTime() + GIVE_UP_COOLDOWN_TICKS);
        markDirty();
    }

    @Nullable
    private BlockState pairedStateFor(@Nullable BlockPos pairedPos, BlockState state) {
        if (pairedPos == null) {
            return null;
        }

        DamageRecord pairedRecord = records.get(pairedPos.asLong());
        return pairedRecord != null ? pairedRecord.state : TwoBlockStates.pairedState(state);
    }

    /// True when the position is settled, placed or dropped as unrepairable.
    private boolean finishRepair(ServerWorld world, RaidAftermathConfig config, BlockPos pos, DamageRecord record) {
        if (!isLoaded(world, pos)) {
            return false;
        }

        BlockState state = record.state;

        if (!BlockStates.isFreeToPlace(world.getBlockState(pos), state)) {
            return removeRecordAndPair(world, pos, record);
        }

        if (!state.canPlaceAt(world, pos)) {
            if (record.canPlaceAtFailSinceTick < 0L) {
                record.canPlaceAtFailSinceTick = world.getTime();
            } else if (world.getTime() - record.canPlaceAtFailSinceTick > CAN_PLACE_AT_TIMEOUT_TICKS) {
                return removeRecordAndPair(world, pos, record);
            }

            record.notBeforeTick = world.getTime() + GIVE_UP_COOLDOWN_TICKS;
            markDirty();
            return true;
        }

        record.canPlaceAtFailSinceTick = -1L;

        BlockPos pairedPos = TwoBlockStates.pairedPosition(pos, state);
        DamageRecord pairedRecord = pairedPos != null ? records.get(pairedPos.asLong()) : null;
        BlockState pairedState = null;

        if (pairedPos != null && pairedRecord != null) {
            if (!isLoaded(world, pairedPos)) {
                return false;
            }

            BlockState pairedRecordState = pairedRecord.state;

            if (!BlockStates.isFreeToPlace(world.getBlockState(pairedPos), pairedRecordState)) {
                return removeRecordAndPair(world, pos, record);
            }

            pairedState = pairedRecordState;
        } else if (pairedPos != null) {
            BlockState derived = TwoBlockStates.pairedState(state);

            if (derived != null) {
                if (!isLoaded(world, pairedPos)) {
                    return false;
                }

                BlockState currentPaired = world.getBlockState(pairedPos);

                if (!currentPaired.equals(derived)) {
                    if (!BlockStates.isFreeToPlace(currentPaired, derived)) {
                        return removeRecordAndPair(world, pos, record);
                    }

                    pairedState = derived;
                }
            }
        }

        if (!world.canPlace(state, pos, ShapeContext.absent()) && !liftStandingMobs(world, pos, state)) {
            return false;
        }

        if (pairedState != null && !world.canPlace(pairedState, pairedPos, ShapeContext.absent())) {
            return false;
        }

        if (config.payFromChests && !takePayment(world, pos, record.villageKey, state)) {
            record.notBeforeTick = world.getTime() + CHEST_MISS_COOLDOWN;
            markDirty();
            return true;
        }

        if (pairedState != null && pairedPos.getY() < pos.getY()) {
            place(world, pairedPos, pairedState);
            place(world, pos, state);
        } else {
            place(world, pos, state);

            if (pairedState != null) {
                place(world, pairedPos, pairedState);
            }
        }

        records.remove(record.pos);

        if (pairedRecord != null) {
            records.remove(pairedRecord.pos);
        }

        markDirty();

        if (openRecordsFor(record.villageKey).isEmpty()) {
            announceGoodAsNew(world, pos);
        }

        return true;
    }

    /// The filled block pushes mobs in its space up onto its top, so a hole never walls a mob in.
    private static boolean liftStandingMobs(ServerWorld world, BlockPos pos, BlockState state) {
        if (!state.isFullCube(world, pos)) {
            return false;
        }

        List<LivingEntity> inside = world.getEntitiesByClass(LivingEntity.class, new Box(pos), LivingEntity::isAlive);
        for (LivingEntity entity : inside) {
            if (entity instanceof PlayerEntity || entity.hasVehicle() || entity.getY() < pos.getY()) {
                return false;
            }

            Box lifted = entity.getBoundingBox().offset(0.0, pos.getY() + 1 - entity.getY(), 0.0);

            if (!world.isSpaceEmpty(entity, lifted)) {
                return false;
            }
        }
        for (LivingEntity entity : inside) {
            entity.requestTeleport(entity.getX(), pos.getY() + 1, entity.getZ());
        }
        return world.canPlace(state, pos, ShapeContext.absent());
    }

    /// Fires only when a placement clears the village's last open record.
    private void announceGoodAsNew(ServerWorld world, BlockPos pos) {
        Vec3d center = Vec3d.ofCenter(pos);
        for (ServerPlayerEntity player : world.getPlayers(EntityPredicates.EXCEPT_SPECTATOR)) {
            if (player.getEntityPos().isInRange(center, ADVANCEMENT_RANGE)) {
                Advancements.grant(player, GOOD_AS_NEW_ADVANCEMENT);
            }
        }
    }

    private void place(ServerWorld world, BlockPos pos, BlockState recorded) {
        BlockState state = BlockStates.withSnowFromAbove(world, pos, recorded);
        world.setBlockState(pos, state, Block.NOTIFY_ALL);
        BlockSoundGroup sounds = state.getSoundGroup();
        world.playSound(null, pos, sounds.getPlaceSound(), SoundCategory.BLOCKS, (sounds.getVolume() + 1.0F) / 2.0F, sounds.getPitch() * 0.8F);
    }

    private boolean takePayment(ServerWorld world, BlockPos anchorPos, long villageKey, BlockState state) {
        Item item = state.getBlock().asItem();

        if (item == Items.AIR) {
            return true;
        }

        if (takeFromChests(world, chestPositions(world, anchorPos, villageKey), item)) {
            return true;
        }

        chestCache.remove(villageKey);
        return takeFromChests(world, chestPositions(world, anchorPos, villageKey), item);
    }

    private boolean takeFromChests(ServerWorld world, List<BlockPos> chests, Item item) {
        for (BlockPos chestPos : chests) {
            if (!isLoaded(world, chestPos)) {
                continue;
            }

            if (!(world.getBlockEntity(chestPos) instanceof Inventory inventory)) {
                continue;
            }

            for (int slot = 0; slot < inventory.size(); slot++) {
                if (inventory.getStack(slot).isOf(item)) {
                    inventory.removeStack(slot, 1);
                    inventory.markDirty();
                    return true;
                }
            }
        }
        return false;
    }

    private List<BlockPos> chestPositions(ServerWorld world, BlockPos anchorPos, long villageKey) {
        return chestCache.computeIfAbsent(
                villageKey,
                key -> VillageLookup.findStartByKey(world, anchorPos, villageKey)
            .map(start -> scanChests(world, start))
            .orElseGet(List::of)
        );
    }

    private List<BlockPos> scanChests(ServerWorld world, StructureStart start) {
        List<BlockPos> found = new ArrayList<>();
        BlockBox box = start.getBoundingBox();
        int minChunkX = box.getMinX() >> 4;
        int maxChunkX = box.getMaxX() >> 4;
        int minChunkZ = box.getMinZ() >> 4;
        int maxChunkZ = box.getMaxZ() >> 4;
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                if (world.getChunkManager().getWorldChunk(chunkX, chunkZ) == null) {
                    continue;
                }

                for (Map.Entry<BlockPos, BlockEntity> entry : world.getChunk(chunkX, chunkZ).getBlockEntities().entrySet()) {
                    BlockEntity blockEntity = entry.getValue();

                    if ((blockEntity instanceof ChestBlockEntity || blockEntity instanceof BarrelBlockEntity) && box.contains(entry.getKey())) {
                        found.add(entry.getKey());
                    }
                }
            }
        }
        return found;
    }

    private static boolean isLoaded(ServerWorld world, BlockPos pos) {
        return world.getChunkManager().getWorldChunk(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }

    private static boolean isEntitySectionLoaded(ServerWorld world, BlockPos pos) {
        return world.isChunkLoaded(new ChunkPos(pos).toLong());
    }

    private NbtCompound toNbt() {
        NbtCompound nbt = new NbtCompound();
        NbtList list = new NbtList();
        for (DamageRecord record : records.values()) {
            NbtCompound entry = new NbtCompound();
            entry.putLong("pos", record.pos);
            entry.put("state", NbtHelper.fromBlockState(record.state));
            entry.putLong("village", record.villageKey);
            entry.putInt("house", record.houseId);
            entry.putLong("not_before", record.notBeforeTick);
            entry.putLong("can_place_fail_since", record.canPlaceAtFailSinceTick);
            entry.putLong("unrepaired_ticks", record.unrepairedTicks);
            list.add(entry);
        }
        nbt.put("records", list);
        nbt.putInt(DATA_VERSION_KEY, DataFix.currentVersion());
        return nbt;
    }

    private static RaidAftermathState fromNbt(NbtCompound nbt, RegistryOps<NbtElement> registryLookup) {
        RaidAftermathState state = new RaidAftermathState();
        int fromVersion = nbt.getInt(DATA_VERSION_KEY, DEFAULT_DATA_VERSION);
        RegistryEntryLookup<Block> blockLookup = registryLookup.getEntryLookup(RegistryKeys.BLOCK).orElseThrow();
        for (NbtElement element : nbt.getListOrEmpty("records")) {
            try {
                NbtCompound entry = (NbtCompound) element;
                NbtCompound stateNbt = DataFix.update(TypeReferences.BLOCK_STATE, entry.getCompoundOrEmpty("state"), fromVersion);
                BlockState blockState = NbtHelper.toBlockState(blockLookup, stateNbt);

                if (blockState.isAir()) {
                    continue;
                }

                long pos = entry.getLong("pos", 0L);
                long failSince = entry.getLong("can_place_fail_since", -1L);
                long unrepairedTicks = entry.getLong("unrepaired_ticks", 0L);
                state.records.put(pos, new DamageRecord(pos, blockState, entry.getLong("village", 0L), entry.getInt("house", 0), entry.getLong("not_before", 0L), failSince, unrepairedTicks));
            } catch (RuntimeException e) {
                RaidAftermath.LOGGER.warn("Dropping unreadable raid_aftermath record: {}", e.getMessage());
            }
        }
        return state;
    }
}
