package com.lion.occupiedvillages.village;

import com.lion.occupiedvillages.OccupiedVillages;
import com.lion.occupiedvillages.access.StructureStartMark;
import com.lion.occupiedvillages.config.OccupiedVillagesConfig;
import com.lion.occupiedvillages.util.DataFix;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import net.minecraft.nbt.NbtOps;
import net.minecraft.registry.RegistryOps;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtLong;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.StructureTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureStart;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.Nullable;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.world.Difficulty;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateType;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.structure.Structure;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/// Villages of one dimension by start chunk: marked, occupied, liberated or skipped.
public class VillageState extends PersistentState {
    private final Map<Long, VillageRecord> villages = new HashMap<>();
    private final Map<Long, ServerBossBar> bossBars = new HashMap<>();
    private final Map<Long, Long> bossBarHideAt = new HashMap<>();
    private final Set<Long> markedVillages = new HashSet<>();
    private final Set<Long> skippedVillages = new HashSet<>();
    private final LongOpenHashSet scannedChunks = new LongOpenHashSet();

    private static final Codec<VillageState> REGISTRY_CODEC = new Codec<>() {
        @Override
        public <T> DataResult<Pair<VillageState, T>> decode(DynamicOps<T> ops, T input) {
            if (!(ops instanceof RegistryOps<T> registryOps)) {
                return DataResult.error(() -> "Registry ops required");
            }

            if (!(ops.convertTo(NbtOps.INSTANCE, input) instanceof NbtCompound nbt)) {
                return DataResult.error(() -> "Compound expected");
            }

            return DataResult.success(Pair.of(fromNbt(nbt, registryOps.withDelegate(NbtOps.INSTANCE)), input));
        }

        @Override
        public <T> DataResult<T> encode(VillageState state, DynamicOps<T> ops, T prefix) {
            if (!(ops instanceof RegistryOps<T> registryOps)) {
                return DataResult.error(() -> "Registry ops required");
            }

            return DataResult.success(NbtOps.INSTANCE.convertTo(ops, state.toNbt(registryOps.withDelegate(NbtOps.INSTANCE))));
        }
    };

    private static final PersistentStateType<VillageState> TYPE = new PersistentStateType<>(
        OccupiedVillages.MOD_ID,
        VillageState::new,
        REGISTRY_CODEC,
        (DataFixTypes) null
    );

    public static VillageState get(ServerWorld world) {
        return world.getPersistentStateManager().getOrCreate(TYPE);
    }

    public boolean isKnown(long key) {
        return villages.containsKey(key);
    }

    public VillageRecord get(long key) {
        return villages.get(key);
    }

    /// The known village whose perimeter holds the column, else the one with the nearest bell within 128 blocks.
    @Nullable
    public Long knownKeyNear(BlockPos pos) {
        Long nearest = null;
        double nearestSq = 128.0 * 128.0;
        for (Map.Entry<Long, VillageRecord> entry : villages.entrySet()) {
            VillageRecord record = entry.getValue();

            if (pos.getX() >= record.perimeterMin.getX() && pos.getX() <= record.perimeterMax.getX()
                && pos.getZ() >= record.perimeterMin.getZ() && pos.getZ() <= record.perimeterMax.getZ()) {
                return entry.getKey();
            }

            double dx = pos.getX() - record.bellPos.getX();
            double dz = pos.getZ() - record.bellPos.getZ();

            if (dx * dx + dz * dz <= nearestSq) {
                nearestSq = dx * dx + dz * dz;
                nearest = entry.getKey();
            }
        }
        return nearest;
    }

    /// The key of the occupied village whose perimeter holds a position, or null.
    @Nullable
    public Long occupiedKeyAt(BlockPos pos) {
        for (Map.Entry<Long, VillageRecord> entry : villages.entrySet()) {
            VillageRecord record = entry.getValue();

            if (record.status == VillageStatus.OCCUPIED && record.contains(pos)) {
                return entry.getKey();
            }
        }
        return null;
    }

    public void put(long key, VillageRecord record) {
        villages.put(key, record);
        markDirty();
    }

    public void liberateNow(ServerWorld world, long key, VillageRecord record) {
        VillageLiberator.liberate(world, record);
        showLiberationBar(world, key, record, OccupiedVillagesConfig.get());
        markDirty();
    }

    public void tick(ServerWorld world) {
        long time = world.getTime();

        if (world.getDifficulty() == Difficulty.PEACEFUL) {
            pauseAllForPeaceful();
        }

        if (time % 40 == 0) {
            checkForNewOccupations(world);
        }

        if (time % 20 == 0) {
            tickOccupiedVillages(world);
        }
    }

    /// Catches a Peaceful window shorter than the 20-tick cycle, before the garrison despawns unseen.
    private void pauseAllForPeaceful() {
        for (VillageRecord record : villages.values()) {
            if (record.status == VillageStatus.OCCUPIED && !record.pausedForPeaceful) {
                record.pausedForPeaceful = true;
                markDirty();
            }
        }
    }

    public void addContributor(long key, UUID playerId) {
        VillageRecord record = villages.get(key);

        if (record != null && record.status == VillageStatus.OCCUPIED && record.contributors.add(playerId)) {
            markDirty();
        }
    }

    /// Drops a garrison member the instant it dies, so a later Peaceful toggle never revives it.
    public void recordGarrisonDeath(long key, UUID uuid) {
        VillageRecord record = villages.get(key);

        if (record != null && record.garrison.removeIf(member -> member.uuid.equals(uuid))) {
            markDirty();
        }
    }

    public void tryTriggerAlarm(
            ServerWorld world,
            long key,
            BlockPos spotterPos,
            ServerPlayerEntity target,
            OccupiedVillagesConfig config
    ) {
        VillageRecord record = villages.get(key);

        if (record == null || record.status != VillageStatus.OCCUPIED || record.alarmInProgress) {
            return;
        }

        long now = world.getTime();

        if (now < record.alarmCooldownUntil) {
            return;
        }

        record.alarmCooldownUntil = now + config.alarmCooldownSeconds * 20L;
        markDirty();

        // setTarget below re-enters this method through MobEntitySetTargetMixin; the flag breaks that loop.
        record.alarmInProgress = true;
        try {
            VillageOccupier.playRaidHorn(world, record.bellPos, config.activationRange);
            for (VillageRecord.GarrisonMember member : record.garrison) {
                Entity entity = world.getEntity(member.uuid);

                if (entity instanceof MobEntity mob && mob.isAlive()) {
                    mob.setTarget(target);
                }
            }
        } finally {
            record.alarmInProgress = false;
        }
    }

    public void healGarrisonNear(ServerWorld world, BlockPos pos, double range) {
        for (VillageRecord record : villages.values()) {
            if (record.status != VillageStatus.OCCUPIED || !record.bellPos.isWithinDistance(pos, range)) {
                continue;
            }

            for (VillageRecord.GarrisonMember member : record.garrison) {
                Entity entity = world.getEntity(member.uuid);

                if (entity instanceof LivingEntity living && living.isAlive()) {
                    living.setHealth(living.getMaxHealth());
                }
            }
        }
    }

    /// Overworld only: `#minecraft:village` and its CTOV extension never generate elsewhere.
    private void checkForNewOccupations(ServerWorld world) {
        if (world.getRegistryKey() != World.OVERWORLD) {
            return;
        }

        OccupiedVillagesConfig config = OccupiedVillagesConfig.get();
        discoverMarkedVillages(world, config);

        if (markedVillages.isEmpty()) {
            return;
        }

        boolean peaceful = world.getDifficulty() == Difficulty.PEACEFUL;
        Registry<Structure> structures = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE);

        Iterator<Long> it = markedVillages.iterator();
        while (it.hasNext()) {
            long key = it.next();

            if (villages.containsKey(key) || skippedVillages.contains(key)) {
                it.remove();
                continue;
            }

            StructureStart start = findStructureStartAt(world, new ChunkPos(key), structures);

            if (start == null) {
                continue;
            }

            if (peaceful) {
                skippedVillages.add(key);
                it.remove();
                markDirty();
                continue;
            }

            VillageOccupier.occupy(world, this, key, start, config);

            if (villages.containsKey(key)) {
                it.remove();
                markDirty();
            }
        }
    }

    /// Finds newly generated marked villages once per loaded chunk, never revisiting a chunk already checked.
    private void discoverMarkedVillages(ServerWorld world, OccupiedVillagesConfig config) {
        Registry<Structure> structures = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE);
        int chunkRadius = Math.floorDiv(config.activationRange, 16) + 1;

        for (ServerPlayerEntity player : world.getPlayers()) {
            if (player.isSpectator()) {
                continue;
            }

            ChunkPos playerChunk = new ChunkPos(player.getBlockPos());

            for (int dx = -chunkRadius; dx <= chunkRadius; dx++) {
                for (int dz = -chunkRadius; dz <= chunkRadius; dz++) {
                    int chunkX = playerChunk.x + dx;
                    int chunkZ = playerChunk.z + dz;
                    long chunkKey = ChunkPos.toLong(chunkX, chunkZ);

                    if (!scannedChunks.add(chunkKey)) {
                        continue;
                    }

                    Chunk chunk = world.getChunkManager().getWorldChunk(chunkX, chunkZ);

                    if (chunk == null) {
                        scannedChunks.remove(chunkKey);
                        continue;
                    }

                    if (!markVillagesReferencedBy(world, chunk, structures)) {
                        scannedChunks.remove(chunkKey);
                    }
                }
            }
        }
        pruneScannedChunks(world, chunkRadius);
    }

    /// Reads only loaded start chunks. Returns false when a start chunk is not loaded.
    private boolean markVillagesReferencedBy(ServerWorld world, Chunk chunk, Registry<Structure> structures) {
        boolean complete = true;
        for (Map.Entry<Structure, LongSet> reference : chunk.getStructureReferences().entrySet()) {
            Structure structure = reference.getKey();

            if (!structures.getEntry(structure).isIn(StructureTags.VILLAGE)) {
                continue;
            }

            for (long startChunkKey : reference.getValue()) {
                ChunkPos startPos = new ChunkPos(startChunkKey);
                Chunk startChunk = world.getChunkManager().getWorldChunk(startPos.x, startPos.z);

                if (startChunk == null) {
                    complete = false;
                    continue;
                }

                StructureStart start = startChunk.getStructureStart(structure);

                if (start == null) {
                    continue;
                }

                long key = start.getPos().toLong();

                if (villages.containsKey(key) || skippedVillages.contains(key)) {
                    continue;
                }

                if (!((Object) start instanceof StructureStartMark mark) || !mark.occupiedVillages$isMarked()) {
                    continue;
                }

                if (markedVillages.add(key)) {
                    markDirty();
                }
            }
        }
        return complete;
    }

    /// Bounds `scannedChunks` to the area players can currently reach, so a long session stays small.
    private void pruneScannedChunks(ServerWorld world, int chunkRadius) {
        if (scannedChunks.isEmpty()) {
            return;
        }

        List<ChunkPos> playerChunks = new ArrayList<>();
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (!player.isSpectator()) {
                playerChunks.add(new ChunkPos(player.getBlockPos()));
            }
        }
        LongIterator it = scannedChunks.iterator();
        while (it.hasNext()) {
            ChunkPos pos = new ChunkPos(it.nextLong());
            boolean near = false;
            for (ChunkPos playerChunk : playerChunks) {
                if (Math.abs(pos.x - playerChunk.x) <= chunkRadius && Math.abs(pos.z - playerChunk.z) <= chunkRadius) {
                    near = true;
                    break;
                }
            }

            if (!near) {
                it.remove();
            }
        }
    }

    private static StructureStart findStructureStartAt(
            ServerWorld world,
            ChunkPos chunkPos,
            Registry<Structure> structures
    ) {
        Chunk chunk = world.getChunkManager().getWorldChunk(chunkPos.x, chunkPos.z);

        if (chunk == null) {
            return null;
        }

        for (Map.Entry<Structure, StructureStart> entry : chunk.getStructureStarts().entrySet()) {
            StructureStart start = entry.getValue();

            if (structures.getEntry(entry.getKey()).isIn(StructureTags.VILLAGE) && start.getPos().toLong() == chunkPos.toLong()) {
                return start;
            }
        }
        return null;
    }

    /// True when `pos` falls inside a village this state still counts as occupied.
    public boolean isInsideOccupiedVillage(BlockPos pos) {
        for (VillageRecord record : villages.values()) {
            if (record.status != VillageStatus.OCCUPIED) {
                continue;
            }

            BlockPos min = record.perimeterMin;
            BlockPos max = record.perimeterMax;

            if (pos.getX() >= min.getX() && pos.getX() <= max.getX()
                && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ()) {
                return true;
            }
        }
        return false;
    }

    private void tickOccupiedVillages(ServerWorld world) {
        OccupiedVillagesConfig config = OccupiedVillagesConfig.get();
        boolean peaceful = world.getDifficulty() == Difficulty.PEACEFUL;
        long time = world.getTime();

        for (Map.Entry<Long, VillageRecord> entry : villages.entrySet()) {
            long key = entry.getKey();
            VillageRecord record = entry.getValue();

            if (record.status == VillageStatus.LIBERATED) {
                if (!record.replacedDoors.isEmpty() && VillageLiberator.restorePendingDoors(world, record)) {
                    markDirty();
                }

                fadeBossBar(world, key);
                continue;
            }

            if (peaceful) {
                ServerBossBar pausedBar = bossBars.get(key);

                if (pausedBar != null) {
                    pausedBar.clearPlayers();
                }

                continue;
            }

            if (record.pausedForPeaceful) {
                record.pausedForPeaceful = false;
                VillageOccupier.markMissingAsPending(world, record);
                markDirty();
            }

            if (VillageOccupier.resolvePendingGarrison(world, record, key)) {
                markDirty();
            }

            if (time - record.lastFreeCaptiveCheck >= 20) {
                record.lastFreeCaptiveCheck = time;

                if (VillageOccupier.tickCaptives(world, record)) {
                    markDirty();
                }
            }

            int alive = countAliveGarrison(world, record);

            if (alive == 0) {
                if (!bellChunkLoaded(world, record.bellPos)) {
                    continue;
                }

                VillageLiberator.liberate(world, record);
                showLiberationBar(world, key, record, config);
                markDirty();
                continue;
            }

            if (!record.reinforcementDone && alive <= Math.max(1, record.initialGarrison / 2)
                    && areaLoaded(world, record.bellPos, 24)) {
                VillageOccupier.reinforce(world, record, key, config);
                record.reinforcementDone = true;
                markDirty();
            }

            updateOccupiedBar(world, key, record, alive, config);
        }
    }

    /// A pending member counts as alive; others are gone only once their last-known neighbourhood loads.
    private int countAliveGarrison(ServerWorld world, VillageRecord record) {
        int alive = 0;
        Iterator<VillageRecord.GarrisonMember> it = record.garrison.iterator();
        while (it.hasNext()) {
            VillageRecord.GarrisonMember member = it.next();

            if (member.pending) {
                alive++;
                continue;
            }

            Entity entity = world.getEntity(member.uuid);

            if (entity instanceof LivingEntity living && living.isAlive()) {
                alive++;
                BlockPos pos = entity.getBlockPos();

                if (!pos.equals(member.lastPos)) {
                    member.lastPos = pos;
                    markDirty();
                }
            } else if (neighborhoodLoaded(world, member.lastPos)) {
                it.remove();
                markDirty();
            } else {
                alive++;
            }
        }
        return alive;
    }

    static boolean neighborhoodLoaded(ServerWorld world, BlockPos pos) {
        int centerX = pos.getX() >> 4;
        int centerZ = pos.getZ() >> 4;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (!world.isChunkLoaded(ChunkPos.toLong(centerX + dx, centerZ + dz))) {
                    return false;
                }
            }
        }
        return true;
    }

    private void updateOccupiedBar(
            ServerWorld world,
            long key,
            VillageRecord record,
            int alive,
            OccupiedVillagesConfig config
    ) {
        Text name = Text.translatableWithFallback("occupied_villages.bossbar.garrison", "Occupied Village: %s occupiers", alive);
        ServerBossBar bar = bossBars.computeIfAbsent(
                key,
                k -> new ServerBossBar(name, BossBar.Color.RED, BossBar.Style.PROGRESS)
        );
        bar.setName(name);
        bar.setPercent(MathHelper.clamp((float) alive / Math.max(1, record.totalGarrisonSpawned), 0.0f, 1.0f));
        syncBarPlayers(bar, world, record.bellPos, config.activationRange);
    }

    /// Rebuilds the bar's audience like vanilla `Raid` does, so a respawned or removed player never sticks.
    private static void syncBarPlayers(ServerBossBar bar, ServerWorld world, BlockPos center, double range) {
        Set<ServerPlayerEntity> current = new HashSet<>(bar.getPlayers());
        List<ServerPlayerEntity> wanted = world.getPlayers(player -> player.isAlive() && center.isWithinDistance(player.getBlockPos(), range));
        // Remove before add: a respawned player shares the old connection, and a late remove hides the bar.
        for (ServerPlayerEntity player : current) {
            if (!wanted.contains(player)) {
                bar.removePlayer(player);
            }
        }
        for (ServerPlayerEntity player : wanted) {
            if (!current.contains(player)) {
                bar.addPlayer(player);
            }
        }
    }

    private void showLiberationBar(ServerWorld world, long key, VillageRecord record, OccupiedVillagesConfig config) {
        ServerBossBar bar = bossBars.get(key);
        Text liberatedName = Text.translatableWithFallback("occupied_villages.bossbar.liberated", "Village Liberated");

        if (bar == null) {
            bar = new ServerBossBar(liberatedName, BossBar.Color.GREEN, BossBar.Style.PROGRESS);
            bossBars.put(key, bar);
        } else {
            bar.setColor(BossBar.Color.GREEN);
            bar.setName(liberatedName);
        }

        bar.setPercent(1.0f);
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (record.bellPos.isWithinDistance(player.getBlockPos(), config.activationRange)) {
                bar.addPlayer(player);
            }
        }
        bossBarHideAt.put(key, world.getTime() + 200L);
    }

    private void fadeBossBar(ServerWorld world, long key) {
        ServerBossBar bar = bossBars.get(key);

        if (bar == null) {
            return;
        }

        Long hideAt = bossBarHideAt.get(key);

        if (hideAt != null && world.getTime() >= hideAt) {
            bar.clearPlayers();
            bossBars.remove(key);
            bossBarHideAt.remove(key);
        }
    }

    public static boolean boxLoaded(ServerWorld world, BlockBox box) {
        int minChunkX = box.getMinX() >> 4;
        int maxChunkX = box.getMaxX() >> 4;
        int minChunkZ = box.getMinZ() >> 4;
        int maxChunkZ = box.getMaxZ() >> 4;
        for (int x = minChunkX; x <= maxChunkX; x++) {
            for (int z = minChunkZ; z <= maxChunkZ; z++) {
                if (world.getChunkManager().getWorldChunk(x, z) == null) {
                    return false;
                }

                if (!world.isChunkLoaded(ChunkPos.toLong(x, z))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean bellChunkLoaded(ServerWorld world, BlockPos bellPos) {
        int x = bellPos.getX() >> 4;
        int z = bellPos.getZ() >> 4;
        return world.getChunkManager().getWorldChunk(x, z) != null && world.isChunkLoaded(ChunkPos.toLong(x, z));
    }

    /// True when every chunk within `radius` blocks of `center` is entity-loaded.
    public static boolean areaLoaded(ServerWorld world, BlockPos center, int radius) {
        int chunkRadius = Math.floorDiv(radius, 16) + 1;
        int centerX = center.getX() >> 4;
        int centerZ = center.getZ() >> 4;
        for (int x = centerX - chunkRadius; x <= centerX + chunkRadius; x++) {
            for (int z = centerZ - chunkRadius; z <= centerZ + chunkRadius; z++) {
                if (world.getChunkManager().getWorldChunk(x, z) == null) {
                    return false;
                }

                if (!world.isChunkLoaded(ChunkPos.toLong(x, z))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static final String DATA_VERSION_KEY = "DataVersion";
    // Files without their own data version were written by Minecraft 1.20.1.
    private static final int DEFAULT_DATA_VERSION = 3465;

    public static VillageState fromNbt(NbtCompound nbt, RegistryOps<NbtElement> registries) {
        VillageState state = new VillageState();
        int fromVersion = nbt.getInt(DATA_VERSION_KEY, DEFAULT_DATA_VERSION);
        for (NbtElement element : nbt.getListOrEmpty("Villages")) {
            try {
                NbtCompound entry = (NbtCompound) element;
                long key = entry.getLong("Key", 0L);
                state.villages.put(key, VillageRecord.fromNbt(key, entry.getCompoundOrEmpty("Record"), registries, fromVersion));
            } catch (Exception e) {
                OccupiedVillages.LOGGER.warn("Skipping malformed village entry", e);
            }
        }
        for (NbtElement element : nbt.getListOrEmpty("MarkedVillages")) {
            if (element instanceof NbtLong value) {
                state.markedVillages.add(value.longValue());
            }
        }
        for (NbtElement element : nbt.getListOrEmpty("SkippedVillages")) {
            if (element instanceof NbtLong value) {
                state.skippedVillages.add(value.longValue());
            }
        }
        return state;
    }

    private NbtCompound toNbt(RegistryOps<NbtElement> registries) {
        NbtCompound nbt = new NbtCompound();
        NbtList list = new NbtList();
        for (Map.Entry<Long, VillageRecord> entry : villages.entrySet()) {
            NbtCompound e = new NbtCompound();
            e.putLong("Key", entry.getKey());
            e.put("Record", entry.getValue().toNbt(registries));
            list.add(e);
        }
        nbt.put("Villages", list);

        NbtList markedList = new NbtList();
        for (long key : markedVillages) {
            markedList.add(NbtLong.of(key));
        }
        nbt.put("MarkedVillages", markedList);

        NbtList skippedList = new NbtList();
        for (long key : skippedVillages) {
            skippedList.add(NbtLong.of(key));
        }
        nbt.put("SkippedVillages", skippedList);

        nbt.putInt(DATA_VERSION_KEY, DataFix.currentVersion());
        return nbt;
    }
}
