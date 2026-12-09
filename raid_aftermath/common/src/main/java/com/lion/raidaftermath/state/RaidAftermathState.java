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
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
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

public class RaidAftermathState extends SavedData {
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
        SoundEvents.VILLAGER_WORK_TOOLSMITH, SoundEvents.VILLAGER_WORK_MASON, SoundEvents.VILLAGER_WORK_WEAPONSMITH
    };
    private static final long TICKS_PER_DAY = 24000L;
    private static final TagKey<VillagerProfession> REPAIRERS =
        TagKey.create(Registries.VILLAGER_PROFESSION, Identifier.fromNamespaceAndPath(RaidAftermath.MOD_ID, "repairers"));

    private static final String DATA_VERSION_KEY = "DataVersion";
    // Files without their own data version were written by Minecraft 1.20.1.
    private static final int DEFAULT_DATA_VERSION = 3465;

    private static final Codec<RaidAftermathState> REGISTRY_CODEC = new Codec<>() {
        @Override
        public <T> DataResult<Pair<RaidAftermathState, T>> decode(DynamicOps<T> ops, T input) {
            if (!(ops instanceof RegistryOps<T> registryOps)) {
                return DataResult.error(() -> "Registry ops required");
            }

            if (!(ops.convertTo(NbtOps.INSTANCE, input) instanceof CompoundTag nbt)) {
                return DataResult.error(() -> "Compound expected");
            }

            return DataResult.success(Pair.of(fromNbt(nbt, registryOps.withParent(NbtOps.INSTANCE)), input));
        }

        @Override
        public <T> DataResult<T> encode(RaidAftermathState state, DynamicOps<T> ops, T prefix) {
            if (!(ops instanceof RegistryOps<T> registryOps)) {
                return DataResult.error(() -> "Registry ops required");
            }

            return DataResult.success(NbtOps.INSTANCE.convertTo(ops, state.toNbt()));
        }
    };

    private static final SavedDataType<RaidAftermathState> TYPE = new SavedDataType<>(
        Identifier.fromNamespaceAndPath(NAME, NAME),
        RaidAftermathState::new,
        REGISTRY_CODEC,
        (DataFixTypes) null
    );

    private final Map<Long, DamageRecord> records = new LinkedHashMap<>();
    private final Map<UUID, WorkerJob> workers = new HashMap<>();
    private final Map<UUID, Long> workerCooldowns = new HashMap<>();
    private final Map<Long, List<BlockPos>> chestCache = new HashMap<>();

    public static RaidAftermathState get(ServerLevel world) {
        return LegacyStateFile.getOrCreate(world, TYPE, NAME);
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
        setDirty();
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
        setDirty();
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

    public void tick(ServerLevel world, RaidAftermathConfig config) {
        workers.entrySet().removeIf(entry -> !records.containsKey(entry.getValue().pos));
        workerCooldowns.values().removeIf(until -> until <= world.getGameTime());

        if (records.isEmpty()) {
            return;
        }

        advanceUnrepairedTicks(world);
        abandonRecords(config);

        if (records.isEmpty() || !world.isBrightOutside()) {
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
    public void holdWorkers(ServerLevel world) {
        long time = world.getGameTime();
        for (Map.Entry<UUID, WorkerJob> entry : workers.entrySet()) {
            WorkerJob job = entry.getValue();

            if (job.activeUntilTick <= time) {
                continue;
            }

            if (!(world.getEntity(entry.getKey()) instanceof Villager villager) || !villager.isAlive()) {
                continue;
            }

            if (hasYieldingActivity(villager)) {
                continue;
            }

            BlockPos standPos = BlockPos.of(job.standPos);

            if (isOverStandPos(villager, standPos)) {
                holdOnStandPos(villager, standPos, BlockPos.of(job.pos));
            }
        }
    }

    /// Only a ticking record's clock moves, so a village the player never revisits waits indefinitely.
    private void advanceUnrepairedTicks(ServerLevel world) {
        boolean changed = false;
        for (DamageRecord record : records.values()) {
            if (world.isPositionEntityTicking(BlockPos.of(record.pos))) {
                record.unrepairedTicks += TICK_INTERVAL;
                changed = true;
            }
        }

        if (changed) {
            setDirty();
        }
    }

    /// Times out a record left unrepaired for abandonAfterDays; the position is forgotten, never dropped.
    private void abandonRecords(RaidAftermathConfig config) {
        long abandonTicks = config.abandonAfterDays * TICKS_PER_DAY;
        boolean changed = records.values().removeIf(record -> record.unrepairedTicks >= abandonTicks);

        if (changed) {
            setDirty();
        }
    }

    /// False only while a partner's chunk is not loaded; the caller must retry later and keep both records.
    private boolean removeRecordAndPair(ServerLevel world, BlockPos pos, DamageRecord record) {
        BlockPos pairedPos = TwoBlockStates.pairedPosition(pos, record.state);

        if (pairedPos != null && records.containsKey(pairedPos.asLong()) && !isLoaded(world, pairedPos)) {
            return false;
        }

        records.remove(pos.asLong());

        if (pairedPos != null) {
            records.remove(pairedPos.asLong());
        }

        setDirty();
        return true;
    }

    private void tickVillage(
            ServerLevel world,
            RaidAftermathConfig config,
            long villageKey,
            List<DamageRecord> villageRecords
    ) {
        BlockPos anyPos = BlockPos.of(villageRecords.get(0).pos);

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
                if (isEntitySectionLoaded(world, BlockPos.of(job.pos))) {
                    finished.add(uuid);
                }

                continue;
            }

            if (!(entity instanceof Villager villager) || !villager.isAlive()) {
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
            || record.notBeforeTick > world.getGameTime()
            || !isLoaded(world, BlockPos.of(record.pos))
            || hasOpenRecordBelow(openYsByColumn, BlockPos.of(record.pos)));

        if (candidates.isEmpty()) {
            return;
        }

        List<Villager> eligible = findEligibleWorkers(world, villageKey, BlockPos.of(candidates.get(0).pos));

        if (eligible.isEmpty()) {
            return;
        }

        Set<Long> recordPositions = recordAndPairedPositions(villageRecords);

        while (activeCount < config.maxWorkersPerVillage && !eligible.isEmpty() && !candidates.isEmpty()) {
            Villager worker = null;
            DamageRecord candidate = null;
            double bestSq = Double.MAX_VALUE;
            for (Villager villager : eligible) {
                for (DamageRecord record : candidates) {
                    double distSq = villager.distanceToSqr(Vec3.atCenterOf(BlockPos.of(record.pos)));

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

            BlockPos pos = BlockPos.of(candidate.pos);
            Set<Long> excludedAndTaken = new HashSet<>(recordPositions);
            excludedAndTaken.addAll(standSpots);
            BlockPos standPos = findStandPos(world, pos, excludedAndTaken, worker);
            candidates.remove(candidate);

            if (standPos == null) {
                // Spots held by other workers free up again, so only a block without any spot pauses.
                if (findStandPos(world, pos, recordPositions, worker) == null) {
                    candidate.notBeforeTick = world.getGameTime() + GIVE_UP_COOLDOWN_TICKS;
                    setDirty();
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
            workers.put(worker.getUUID(), new WorkerJob(villageKey, candidate.pos, standPos.asLong()));
            BehaviorUtils.setWalkAndLookTargetMemories(worker, standPos, 0.5F, 0);
            activeCount++;
        }
    }

    private List<Villager> findEligibleWorkers(ServerLevel world, long villageKey, BlockPos anchorPos) {
        StructureStart start = VillageLookup.findStartByKey(world, anchorPos, villageKey).orElse(null);

        if (start == null) {
            return List.of();
        }

        return world.getEntitiesOfClass(
                Villager.class,
                AABB.of(start.getBoundingBox()),
                villager -> !villager.isBaby() && !villager.isSleeping() && !villager.isPassenger()
                && !workers.containsKey(villager.getUUID()) && !hasYieldingActivity(villager)
                && !isOnCooldown(world, villager) && isRepairProfession(villager) && livesIn(start, villager)
        );
    }

    private static boolean hasYieldingActivity(Villager villager) {
        for (Activity activity : YIELDING_ACTIVITIES) {
            if (villager.getBrain().isActive(activity)) {
                return true;
            }
        }
        return false;
    }

    private static boolean livesIn(StructureStart start, Villager villager) {
        return hasMemoryInPiece(start, villager, MemoryModuleType.HOME)
            || hasMemoryInPiece(start, villager, MemoryModuleType.JOB_SITE)
            || hasMeetingPointInStart(start, villager);
    }

    private static boolean hasMemoryInPiece(StructureStart start, Villager villager, MemoryModuleType<GlobalPos> type) {
        return villager.getBrain().getMemory(type)
            .filter(memory -> memory.dimension() == villager.level().dimension())
            .filter(memory -> VillageLookup.pieceIndex(start, memory.pos()).isPresent())
            .isPresent();
    }

    /// The village bell lies in the center piece, so use the whole start box.
    private static boolean hasMeetingPointInStart(StructureStart start, Villager villager) {
        return villager.getBrain().getMemory(MemoryModuleType.MEETING_POINT)
            .filter(memory -> memory.dimension() == villager.level().dimension())
            .filter(memory -> start.getBoundingBox().isInside(memory.pos()))
            .isPresent();
    }

    private boolean isOnCooldown(ServerLevel world, Villager villager) {
        Long until = workerCooldowns.get(villager.getUUID());
        return until != null && until > world.getGameTime();
    }

    private static boolean isRepairProfession(Villager villager) {
        return villager.getVillagerData().profession().is(REPAIRERS);
    }

    private static Map<Long, TreeSet<Integer>> openYsByColumn(List<DamageRecord> villageRecords) {
        Map<Long, TreeSet<Integer>> result = new HashMap<>();
        for (DamageRecord record : villageRecords) {
            BlockPos pos = BlockPos.of(record.pos);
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
    private static BlockPos findStandPos(ServerLevel world, BlockPos target, Set<Long> excluded, Villager villager) {
        BlockPos best = null;
        double bestDistSq = Double.MAX_VALUE;
        double bestVillagerDistSq = Double.MAX_VALUE;
        for (int dy = -STAND_SEARCH_DOWN; dy <= STAND_SEARCH_UP; dy++) {
            for (int dx = -STAND_SEARCH_HORIZONTAL; dx <= STAND_SEARCH_HORIZONTAL; dx++) {
                for (int dz = -STAND_SEARCH_HORIZONTAL; dz <= STAND_SEARCH_HORIZONTAL; dz++) {
                    if (dx * dx + dz * dz > STAND_SPOT_REACH_SQ || (dx == 0 && dy == 0 && dz == 0)) {
                        continue;
                    }

                    BlockPos candidate = target.offset(dx, dy, dz);

                    if (excluded.contains(candidate.asLong()) || excluded.contains(candidate.above().asLong())) {
                        continue;
                    }

                    if (!isStandable(world, villager, candidate)) {
                        continue;
                    }

                    double distSq = candidate.distToCenterSqr(Vec3.atCenterOf(target));
                    double villagerDistSq = villager.distanceToSqr(Vec3.atCenterOf(candidate));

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
            ServerLevel world,
            Villager villager,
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
            BlockPos pairedPos = TwoBlockStates.pairedPosition(BlockPos.of(record.pos), record.state);

            if (pairedPos != null) {
                positions.add(pairedPos.asLong());
            }
        }
        return positions;
    }

    private static boolean isStandable(ServerLevel world, Villager villager, BlockPos pos) {
        if (!isNeighborhoodLoaded(world, pos)) {
            return false;
        }

        if (landNodeType(villager, pos) != PathType.WALKABLE) {
            return false;
        }

        return world.getBlockState(pos.above()).getCollisionShape(world, pos.above()).isEmpty();
    }

    /// The land node type also reads the blocks one step around the position.
    private static boolean isNeighborhoodLoaded(ServerLevel world, BlockPos pos) {
        return isLoaded(world, pos.offset(-1, 0, -1)) && isLoaded(world, pos.offset(1, 0, -1))
            && isLoaded(world, pos.offset(-1, 0, 1)) && isLoaded(world, pos.offset(1, 0, 1));
    }

    private static PathType landNodeType(Villager villager, BlockPos pos) {
        return WalkNodeEvaluator.getPathTypeStatic(villager, pos);
    }

    /// True only when the recorded state has real collision, so a villager may overlap a torch or sign.
    private static boolean blocksStanding(ServerLevel world, Villager villager, BlockPos pos, BlockState state) {
        return !state.getCollisionShape(world, pos).isEmpty() && isStandingOn(villager, pos);
    }

    private static boolean isStandingOn(Villager villager, BlockPos pos) {
        return villager.getBoundingBox().intersects(new AABB(pos));
    }

    private static SoundEvent workSound(ServerLevel world, BlockState state) {
        int pick = world.getRandom().nextInt(WORK_SOUNDS.length + 1);
        return pick < WORK_SOUNDS.length ? WORK_SOUNDS[pick] : state.getSoundType().getHitSound();
    }

    /// Returns true when the job ends, repaired or abandoned.
    private boolean progressWorker(
            ServerLevel world,
            RaidAftermathConfig config,
            Villager villager,
            WorkerJob job,
            DamageRecord record
    ) {
        BlockPos pos = BlockPos.of(job.pos);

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
    private boolean countIdleTicks(ServerLevel world, Villager villager, WorkerJob job, DamageRecord record) {
        job.idleTicks += TICK_INTERVAL;

        if (job.idleTicks > GIVE_UP_TICKS) {
            pause(world, villager, record);
            return true;
        }

        return false;
    }

    /// False while the villager walks, yields to a vanilla activity or overlaps the target.
    private boolean workStep(ServerLevel world, Villager villager, WorkerJob job, BlockPos pos, BlockState state) {
        if (hasYieldingActivity(villager)) {
            return false;
        }

        job.activeUntilTick = world.getGameTime() + TICK_INTERVAL;
        BlockPos standPos = BlockPos.of(job.standPos);

        if (!isOverStandPos(villager, standPos)) {
            BehaviorUtils.setWalkAndLookTargetMemories(villager, standPos, 0.5F, 0);
            return false;
        }

        holdOnStandPos(villager, standPos, pos);

        if (overlapsTarget(world, villager, pos, state)) {
            return false;
        }

        world.sendParticles(
                new BlockParticleOption(ParticleTypes.BLOCK, state),
                pos.getX() + 0.5,
                pos.getY() + 0.5,
                pos.getZ() + 0.5,
                6,
                0.3,
                0.3,
                0.3,
                0.0
        );
        villager.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
        world.playSound(null, pos, workSound(world, state), SoundSource.BLOCKS, 0.4F, 0.85F + world.getRandom().nextFloat() * 0.3F);
        return true;
    }

    private boolean overlapsTarget(ServerLevel world, Villager villager, BlockPos pos, BlockState state) {
        BlockPos pairedPos = TwoBlockStates.pairedPosition(pos, state);
        BlockState pairedState = pairedStateFor(pairedPos, state);
        return blocksStanding(world, villager, pos, state)
            || (pairedState != null && blocksStanding(world, villager, pairedPos, pairedState));
    }

    /// Brain walking stops up to half a block off the stand spot; the move control centers the villager.
    private static void holdOnStandPos(Villager villager, BlockPos standPos, BlockPos target) {
        villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        villager.getNavigation().stop();
        double dx = standPos.getX() + 0.5 - villager.getX();
        double dz = standPos.getZ() + 0.5 - villager.getZ();

        if (dx * dx + dz * dz > CENTER_TOLERANCE_SQ) {
            villager.getMoveControl().setWantedPosition(standPos.getX() + 0.5, villager.getY(), standPos.getZ() + 0.5, 0.5);
        }

        villager.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new BlockPosTracker(target));
    }

    /// Column test as in vanilla path following; on a path block or slab the feet are below the stand spot.
    private static boolean isOverStandPos(Villager villager, BlockPos standPos) {
        return villager.getBlockX() == standPos.getX()
            && villager.getBlockZ() == standPos.getZ()
            && Math.abs(villager.getY() - standPos.getY()) < 1.0;
    }

    /// A null path means the villager is not on the ground yet; the give-up timer still applies then.
    private static boolean canWalkTo(Villager villager, BlockPos standPos) {
        Path path = villager.getNavigation().createPath(standPos, 0);
        return path == null || path.canReach();
    }

    private void pause(ServerLevel world, Villager villager, DamageRecord record) {
        record.notBeforeTick = world.getGameTime() + GIVE_UP_COOLDOWN_TICKS;
        workerCooldowns.put(villager.getUUID(), world.getGameTime() + GIVE_UP_COOLDOWN_TICKS);
        setDirty();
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
    private boolean finishRepair(ServerLevel world, RaidAftermathConfig config, BlockPos pos, DamageRecord record) {
        if (!isLoaded(world, pos)) {
            return false;
        }

        BlockState state = record.state;

        if (!BlockStates.isFreeToPlace(world.getBlockState(pos), state)) {
            return removeRecordAndPair(world, pos, record);
        }

        if (!state.canSurvive(world, pos)) {
            if (record.canPlaceAtFailSinceTick < 0L) {
                record.canPlaceAtFailSinceTick = world.getGameTime();
            } else if (world.getGameTime() - record.canPlaceAtFailSinceTick > CAN_PLACE_AT_TIMEOUT_TICKS) {
                return removeRecordAndPair(world, pos, record);
            }

            record.notBeforeTick = world.getGameTime() + GIVE_UP_COOLDOWN_TICKS;
            setDirty();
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

        if (!world.isUnobstructed(state, pos, CollisionContext.empty()) && !liftStandingMobs(world, pos, state)) {
            return false;
        }

        if (pairedState != null && !world.isUnobstructed(pairedState, pairedPos, CollisionContext.empty())) {
            return false;
        }

        if (config.payFromChests && !takePayment(world, pos, record.villageKey, state)) {
            record.notBeforeTick = world.getGameTime() + CHEST_MISS_COOLDOWN;
            setDirty();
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

        setDirty();

        if (openRecordsFor(record.villageKey).isEmpty()) {
            announceGoodAsNew(world, pos);
        }

        return true;
    }

    /// The filled block pushes mobs in its space up onto its top, so a hole never walls a mob in.
    private static boolean liftStandingMobs(ServerLevel world, BlockPos pos, BlockState state) {
        if (!state.isCollisionShapeFullBlock(world, pos)) {
            return false;
        }

        List<LivingEntity> inside = world.getEntitiesOfClass(LivingEntity.class, new AABB(pos), LivingEntity::isAlive);
        for (LivingEntity entity : inside) {
            if (entity instanceof Player || entity.isPassenger() || entity.getY() < pos.getY()) {
                return false;
            }

            AABB lifted = entity.getBoundingBox().move(0.0, pos.getY() + 1 - entity.getY(), 0.0);

            if (!world.noCollision(entity, lifted)) {
                return false;
            }
        }
        for (LivingEntity entity : inside) {
            entity.teleportTo(entity.getX(), pos.getY() + 1, entity.getZ());
        }
        return world.isUnobstructed(state, pos, CollisionContext.empty());
    }

    /// Fires only when a placement clears the village's last open record.
    private void announceGoodAsNew(ServerLevel world, BlockPos pos) {
        Vec3 center = Vec3.atCenterOf(pos);
        for (ServerPlayer player : world.getPlayers(EntitySelector.NO_SPECTATORS)) {
            if (player.position().closerThan(center, ADVANCEMENT_RANGE)) {
                Advancements.grant(player, GOOD_AS_NEW_ADVANCEMENT);
            }
        }
    }

    private void place(ServerLevel world, BlockPos pos, BlockState recorded) {
        BlockState state = BlockStates.withSnowFromAbove(world, pos, recorded);
        world.setBlock(pos, state, Block.UPDATE_ALL);
        SoundType sounds = state.getSoundType();
        world.playSound(null, pos, sounds.getPlaceSound(), SoundSource.BLOCKS, (sounds.getVolume() + 1.0F) / 2.0F, sounds.getPitch() * 0.8F);
    }

    private boolean takePayment(ServerLevel world, BlockPos anchorPos, long villageKey, BlockState state) {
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

    private boolean takeFromChests(ServerLevel world, List<BlockPos> chests, Item item) {
        for (BlockPos chestPos : chests) {
            if (!isLoaded(world, chestPos)) {
                continue;
            }

            if (!(world.getBlockEntity(chestPos) instanceof Container inventory)) {
                continue;
            }

            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                if (inventory.getItem(slot).is(item)) {
                    inventory.removeItem(slot, 1);
                    inventory.setChanged();
                    return true;
                }
            }
        }
        return false;
    }

    private List<BlockPos> chestPositions(ServerLevel world, BlockPos anchorPos, long villageKey) {
        return chestCache.computeIfAbsent(
                villageKey,
                key -> VillageLookup.findStartByKey(world, anchorPos, villageKey)
            .map(start -> scanChests(world, start))
            .orElseGet(List::of)
        );
    }

    private List<BlockPos> scanChests(ServerLevel world, StructureStart start) {
        List<BlockPos> found = new ArrayList<>();
        BoundingBox box = start.getBoundingBox();
        int minChunkX = box.minX() >> 4;
        int maxChunkX = box.maxX() >> 4;
        int minChunkZ = box.minZ() >> 4;
        int maxChunkZ = box.maxZ() >> 4;
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                if (world.getChunkSource().getChunkNow(chunkX, chunkZ) == null) {
                    continue;
                }

                for (Map.Entry<BlockPos, BlockEntity> entry : world.getChunk(chunkX, chunkZ).getBlockEntities().entrySet()) {
                    BlockEntity blockEntity = entry.getValue();

                    if ((blockEntity instanceof ChestBlockEntity || blockEntity instanceof BarrelBlockEntity) && box.isInside(entry.getKey())) {
                        found.add(entry.getKey());
                    }
                }
            }
        }
        return found;
    }

    private static boolean isLoaded(ServerLevel world, BlockPos pos) {
        return world.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }

    private static boolean isEntitySectionLoaded(ServerLevel world, BlockPos pos) {
        return world.areEntitiesLoaded(ChunkPos.pack(pos));
    }

    private CompoundTag toNbt() {
        CompoundTag nbt = new CompoundTag();
        ListTag list = new ListTag();
        for (DamageRecord record : records.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putLong("pos", record.pos);
            entry.put("state", NbtUtils.writeBlockState(record.state));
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

    private static RaidAftermathState fromNbt(CompoundTag nbt, RegistryOps<Tag> registryLookup) {
        RaidAftermathState state = new RaidAftermathState();
        int fromVersion = nbt.getIntOr(DATA_VERSION_KEY, DEFAULT_DATA_VERSION);
        HolderGetter<Block> blockLookup = registryLookup.getter(Registries.BLOCK).orElseThrow();
        for (Tag element : nbt.getListOrEmpty("records")) {
            try {
                CompoundTag entry = (CompoundTag) element;
                CompoundTag stateNbt = DataFix.update(References.BLOCK_STATE, entry.getCompoundOrEmpty("state"), fromVersion);
                BlockState blockState = NbtUtils.readBlockState(blockLookup, stateNbt);

                if (blockState.isAir()) {
                    continue;
                }

                long pos = entry.getLongOr("pos", 0L);
                long failSince = entry.getLongOr("can_place_fail_since", -1L);
                long unrepairedTicks = entry.getLongOr("unrepaired_ticks", 0L);
                state.records.put(pos, new DamageRecord(pos, blockState, entry.getLongOr("village", 0L), entry.getIntOr("house", 0), entry.getLongOr("not_before", 0L), failSince, unrepairedTicks));
            } catch (RuntimeException e) {
                RaidAftermath.LOGGER.warn("Dropping unreadable raid_aftermath record: {}", e.getMessage());
            }
        }
        return state;
    }
}
