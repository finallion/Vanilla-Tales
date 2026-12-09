package com.lion.occupiedvillages.village;

import com.lion.occupiedvillages.OccupiedVillages;
import com.lion.occupiedvillages.access.StructureStartMark;
import com.lion.occupiedvillages.config.OccupiedVillagesConfig;
import com.lion.occupiedvillages.util.DataFix;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.Mth;
import net.minecraft.util.datafix.DataFixTypes;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/// Villages of one dimension by start chunk: marked, occupied, liberated or skipped.
public class VillageState extends SavedData {
    private final Map<Long, VillageRecord> villages = new HashMap<>();
    private final Map<Long, ServerBossEvent> bossBars = new HashMap<>();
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

            if (!(ops.convertTo(NbtOps.INSTANCE, input) instanceof CompoundTag nbt)) {
                return DataResult.error(() -> "Compound expected");
            }

            return DataResult.success(Pair.of(fromNbt(nbt, registryOps.withParent(NbtOps.INSTANCE)), input));
        }

        @Override
        public <T> DataResult<T> encode(VillageState state, DynamicOps<T> ops, T prefix) {
            if (!(ops instanceof RegistryOps<T> registryOps)) {
                return DataResult.error(() -> "Registry ops required");
            }

            return DataResult.success(NbtOps.INSTANCE.convertTo(ops, state.toNbt(registryOps.withParent(NbtOps.INSTANCE))));
        }
    };

    private static final SavedDataType<VillageState> TYPE = new SavedDataType<>(
        Identifier.fromNamespaceAndPath(OccupiedVillages.MOD_ID, OccupiedVillages.MOD_ID),
        VillageState::new,
        REGISTRY_CODEC,
        (DataFixTypes) null
    );

    public static VillageState get(ServerLevel world) {
        return LegacyStateFile.getOrCreate(world, TYPE, OccupiedVillages.MOD_ID);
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
        setDirty();
    }

    public void liberateNow(ServerLevel world, long key, VillageRecord record) {
        VillageLiberator.liberate(world, record);
        showLiberationBar(world, key, record, OccupiedVillagesConfig.get());
        setDirty();
    }

    public void tick(ServerLevel world) {
        long time = world.getGameTime();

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
                setDirty();
            }
        }
    }

    public void addContributor(long key, UUID playerId) {
        VillageRecord record = villages.get(key);

        if (record != null && record.status == VillageStatus.OCCUPIED && record.contributors.add(playerId)) {
            setDirty();
        }
    }

    /// Drops a garrison member the instant it dies, so a later Peaceful toggle never revives it.
    public void recordGarrisonDeath(long key, UUID uuid) {
        VillageRecord record = villages.get(key);

        if (record != null && record.garrison.removeIf(member -> member.uuid.equals(uuid))) {
            setDirty();
        }
    }

    public void tryTriggerAlarm(
            ServerLevel world,
            long key,
            BlockPos spotterPos,
            ServerPlayer target,
            OccupiedVillagesConfig config
    ) {
        VillageRecord record = villages.get(key);

        if (record == null || record.status != VillageStatus.OCCUPIED || record.alarmInProgress) {
            return;
        }

        long now = world.getGameTime();

        if (now < record.alarmCooldownUntil) {
            return;
        }

        record.alarmCooldownUntil = now + config.alarmCooldownSeconds * 20L;
        setDirty();

        // setTarget below re-enters this method through MobEntitySetTargetMixin; the flag breaks that loop.
        record.alarmInProgress = true;
        try {
            VillageOccupier.playRaidHorn(world, record.bellPos, config.activationRange);
            for (VillageRecord.GarrisonMember member : record.garrison) {
                Entity entity = world.getEntity(member.uuid);

                if (entity instanceof Mob mob && mob.isAlive()) {
                    mob.setTarget(target);
                }
            }
        } finally {
            record.alarmInProgress = false;
        }
    }

    public void healGarrisonNear(ServerLevel world, BlockPos pos, double range) {
        for (VillageRecord record : villages.values()) {
            if (record.status != VillageStatus.OCCUPIED || !record.bellPos.closerThan(pos, range)) {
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
    private void checkForNewOccupations(ServerLevel world) {
        if (world.dimension() != Level.OVERWORLD) {
            return;
        }

        OccupiedVillagesConfig config = OccupiedVillagesConfig.get();
        discoverMarkedVillages(world, config);

        if (markedVillages.isEmpty()) {
            return;
        }

        boolean peaceful = world.getDifficulty() == Difficulty.PEACEFUL;
        Registry<Structure> structures = world.registryAccess().lookupOrThrow(Registries.STRUCTURE);

        Iterator<Long> it = markedVillages.iterator();
        while (it.hasNext()) {
            long key = it.next();

            if (villages.containsKey(key) || skippedVillages.contains(key)) {
                it.remove();
                continue;
            }

            StructureStart start = findStructureStartAt(world, ChunkPos.unpack(key), structures);

            if (start == null) {
                continue;
            }

            if (peaceful) {
                skippedVillages.add(key);
                it.remove();
                setDirty();
                continue;
            }

            VillageOccupier.occupy(world, this, key, start, config);

            if (villages.containsKey(key)) {
                it.remove();
                setDirty();
            }
        }
    }

    /// Finds newly generated marked villages once per loaded chunk, never revisiting a chunk already checked.
    private void discoverMarkedVillages(ServerLevel world, OccupiedVillagesConfig config) {
        Registry<Structure> structures = world.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        int chunkRadius = Math.floorDiv(config.activationRange, 16) + 1;

        for (ServerPlayer player : world.players()) {
            if (player.isSpectator()) {
                continue;
            }

            ChunkPos playerChunk = ChunkPos.containing(player.blockPosition());

            for (int dx = -chunkRadius; dx <= chunkRadius; dx++) {
                for (int dz = -chunkRadius; dz <= chunkRadius; dz++) {
                    int chunkX = playerChunk.x() + dx;
                    int chunkZ = playerChunk.z() + dz;
                    long chunkKey = ChunkPos.pack(chunkX, chunkZ);

                    if (!scannedChunks.add(chunkKey)) {
                        continue;
                    }

                    ChunkAccess chunk = world.getChunkSource().getChunkNow(chunkX, chunkZ);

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
    private boolean markVillagesReferencedBy(ServerLevel world, ChunkAccess chunk, Registry<Structure> structures) {
        boolean complete = true;
        for (Map.Entry<Structure, LongSet> reference : chunk.getAllReferences().entrySet()) {
            Structure structure = reference.getKey();

            if (!structures.wrapAsHolder(structure).is(StructureTags.VILLAGE)) {
                continue;
            }

            for (long startChunkKey : reference.getValue()) {
                ChunkPos startPos = ChunkPos.unpack(startChunkKey);
                ChunkAccess startChunk = world.getChunkSource().getChunkNow(startPos.x(), startPos.z());

                if (startChunk == null) {
                    complete = false;
                    continue;
                }

                StructureStart start = startChunk.getStartForStructure(structure);

                if (start == null) {
                    continue;
                }

                long key = start.getChunkPos().pack();

                if (villages.containsKey(key) || skippedVillages.contains(key)) {
                    continue;
                }

                if (!((Object) start instanceof StructureStartMark mark) || !mark.occupiedVillages$isMarked()) {
                    continue;
                }

                if (markedVillages.add(key)) {
                    setDirty();
                }
            }
        }
        return complete;
    }

    /// Bounds `scannedChunks` to the area players can currently reach, so a long session stays small.
    private void pruneScannedChunks(ServerLevel world, int chunkRadius) {
        if (scannedChunks.isEmpty()) {
            return;
        }

        List<ChunkPos> playerChunks = new ArrayList<>();
        for (ServerPlayer player : world.players()) {
            if (!player.isSpectator()) {
                playerChunks.add(ChunkPos.containing(player.blockPosition()));
            }
        }
        LongIterator it = scannedChunks.iterator();
        while (it.hasNext()) {
            ChunkPos pos = ChunkPos.unpack(it.nextLong());
            boolean near = false;
            for (ChunkPos playerChunk : playerChunks) {
                if (Math.abs(pos.x() - playerChunk.x()) <= chunkRadius && Math.abs(pos.z() - playerChunk.z()) <= chunkRadius) {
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
            ServerLevel world,
            ChunkPos chunkPos,
            Registry<Structure> structures
    ) {
        ChunkAccess chunk = world.getChunkSource().getChunkNow(chunkPos.x(), chunkPos.z());

        if (chunk == null) {
            return null;
        }

        for (Map.Entry<Structure, StructureStart> entry : chunk.getAllStarts().entrySet()) {
            StructureStart start = entry.getValue();

            if (structures.wrapAsHolder(entry.getKey()).is(StructureTags.VILLAGE) && start.getChunkPos().pack() == chunkPos.pack()) {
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

    private void tickOccupiedVillages(ServerLevel world) {
        OccupiedVillagesConfig config = OccupiedVillagesConfig.get();
        boolean peaceful = world.getDifficulty() == Difficulty.PEACEFUL;
        long time = world.getGameTime();

        for (Map.Entry<Long, VillageRecord> entry : villages.entrySet()) {
            long key = entry.getKey();
            VillageRecord record = entry.getValue();

            if (record.status == VillageStatus.LIBERATED) {
                if (!record.replacedDoors.isEmpty() && VillageLiberator.restorePendingDoors(world, record)) {
                    setDirty();
                }

                fadeBossBar(world, key);
                continue;
            }

            if (peaceful) {
                ServerBossEvent pausedBar = bossBars.get(key);

                if (pausedBar != null) {
                    pausedBar.removeAllPlayers();
                }

                continue;
            }

            if (record.pausedForPeaceful) {
                record.pausedForPeaceful = false;
                VillageOccupier.markMissingAsPending(world, record);
                setDirty();
            }

            if (VillageOccupier.resolvePendingGarrison(world, record, key)) {
                setDirty();
            }

            if (time - record.lastFreeCaptiveCheck >= 20) {
                record.lastFreeCaptiveCheck = time;

                if (VillageOccupier.tickCaptives(world, record)) {
                    setDirty();
                }
            }

            int alive = countAliveGarrison(world, record);

            if (alive == 0) {
                if (!bellChunkLoaded(world, record.bellPos)) {
                    continue;
                }

                VillageLiberator.liberate(world, record);
                showLiberationBar(world, key, record, config);
                setDirty();
                continue;
            }

            if (!record.reinforcementDone && alive <= Math.max(1, record.initialGarrison / 2)
                    && areaLoaded(world, record.bellPos, 24)) {
                VillageOccupier.reinforce(world, record, key, config);
                record.reinforcementDone = true;
                setDirty();
            }

            updateOccupiedBar(world, key, record, alive, config);
        }
    }

    /// A pending member counts as alive; others are gone only once their last-known neighbourhood loads.
    private int countAliveGarrison(ServerLevel world, VillageRecord record) {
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
                BlockPos pos = entity.blockPosition();

                if (!pos.equals(member.lastPos)) {
                    member.lastPos = pos;
                    setDirty();
                }
            } else if (neighborhoodLoaded(world, member.lastPos)) {
                it.remove();
                setDirty();
            } else {
                alive++;
            }
        }
        return alive;
    }

    static boolean neighborhoodLoaded(ServerLevel world, BlockPos pos) {
        int centerX = pos.getX() >> 4;
        int centerZ = pos.getZ() >> 4;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (!world.areEntitiesLoaded(ChunkPos.pack(centerX + dx, centerZ + dz))) {
                    return false;
                }
            }
        }
        return true;
    }

    private void updateOccupiedBar(
            ServerLevel world,
            long key,
            VillageRecord record,
            int alive,
            OccupiedVillagesConfig config
    ) {
        Component name = Component.translatableWithFallback("occupied_villages.bossbar.garrison", "Occupied Village: %s occupiers", alive);
        ServerBossEvent bar = bossBars.computeIfAbsent(
                key,
                k -> new ServerBossEvent(UUID.randomUUID(), name, BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS)
        );
        bar.setName(name);
        bar.setProgress(Mth.clamp((float) alive / Math.max(1, record.totalGarrisonSpawned), 0.0f, 1.0f));
        syncBarPlayers(bar, world, record.bellPos, config.activationRange);
    }

    /// Rebuilds the bar's audience like vanilla `Raid` does, so a respawned or removed player never sticks.
    private static void syncBarPlayers(ServerBossEvent bar, ServerLevel world, BlockPos center, double range) {
        Set<ServerPlayer> current = new HashSet<>(bar.getPlayers());
        List<ServerPlayer> wanted = world.getPlayers(player -> player.isAlive() && center.closerThan(player.blockPosition(), range));
        // Remove before add: a respawned player shares the old connection, and a late remove hides the bar.
        for (ServerPlayer player : current) {
            if (!wanted.contains(player)) {
                bar.removePlayer(player);
            }
        }
        for (ServerPlayer player : wanted) {
            if (!current.contains(player)) {
                bar.addPlayer(player);
            }
        }
    }

    private void showLiberationBar(ServerLevel world, long key, VillageRecord record, OccupiedVillagesConfig config) {
        ServerBossEvent bar = bossBars.get(key);
        Component liberatedName = Component.translatableWithFallback("occupied_villages.bossbar.liberated", "Village Liberated");

        if (bar == null) {
            bar = new ServerBossEvent(UUID.randomUUID(), liberatedName, BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.PROGRESS);
            bossBars.put(key, bar);
        } else {
            bar.setColor(BossEvent.BossBarColor.GREEN);
            bar.setName(liberatedName);
        }

        bar.setProgress(1.0f);
        for (ServerPlayer player : world.players()) {
            if (record.bellPos.closerThan(player.blockPosition(), config.activationRange)) {
                bar.addPlayer(player);
            }
        }
        bossBarHideAt.put(key, world.getGameTime() + 200L);
    }

    private void fadeBossBar(ServerLevel world, long key) {
        ServerBossEvent bar = bossBars.get(key);

        if (bar == null) {
            return;
        }

        Long hideAt = bossBarHideAt.get(key);

        if (hideAt != null && world.getGameTime() >= hideAt) {
            bar.removeAllPlayers();
            bossBars.remove(key);
            bossBarHideAt.remove(key);
        }
    }

    public static boolean boxLoaded(ServerLevel world, BoundingBox box) {
        int minChunkX = box.minX() >> 4;
        int maxChunkX = box.maxX() >> 4;
        int minChunkZ = box.minZ() >> 4;
        int maxChunkZ = box.maxZ() >> 4;
        for (int x = minChunkX; x <= maxChunkX; x++) {
            for (int z = minChunkZ; z <= maxChunkZ; z++) {
                if (world.getChunkSource().getChunkNow(x, z) == null) {
                    return false;
                }

                if (!world.areEntitiesLoaded(ChunkPos.pack(x, z))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean bellChunkLoaded(ServerLevel world, BlockPos bellPos) {
        int x = bellPos.getX() >> 4;
        int z = bellPos.getZ() >> 4;
        return world.getChunkSource().getChunkNow(x, z) != null && world.areEntitiesLoaded(ChunkPos.pack(x, z));
    }

    /// True when every chunk within `radius` blocks of `center` is entity-loaded.
    public static boolean areaLoaded(ServerLevel world, BlockPos center, int radius) {
        int chunkRadius = Math.floorDiv(radius, 16) + 1;
        int centerX = center.getX() >> 4;
        int centerZ = center.getZ() >> 4;
        for (int x = centerX - chunkRadius; x <= centerX + chunkRadius; x++) {
            for (int z = centerZ - chunkRadius; z <= centerZ + chunkRadius; z++) {
                if (world.getChunkSource().getChunkNow(x, z) == null) {
                    return false;
                }

                if (!world.areEntitiesLoaded(ChunkPos.pack(x, z))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static final String DATA_VERSION_KEY = "DataVersion";
    // Files without their own data version were written by Minecraft 1.20.1.
    private static final int DEFAULT_DATA_VERSION = 3465;

    public static VillageState fromNbt(CompoundTag nbt, RegistryOps<Tag> registries) {
        VillageState state = new VillageState();
        int fromVersion = nbt.getIntOr(DATA_VERSION_KEY, DEFAULT_DATA_VERSION);
        for (Tag element : nbt.getListOrEmpty("Villages")) {
            try {
                CompoundTag entry = (CompoundTag) element;
                long key = entry.getLongOr("Key", 0L);
                state.villages.put(key, VillageRecord.fromNbt(key, entry.getCompoundOrEmpty("Record"), registries, fromVersion));
            } catch (Exception e) {
                OccupiedVillages.LOGGER.warn("Skipping malformed village entry", e);
            }
        }
        for (Tag element : nbt.getListOrEmpty("MarkedVillages")) {
            if (element instanceof LongTag value) {
                state.markedVillages.add(value.longValue());
            }
        }
        for (Tag element : nbt.getListOrEmpty("SkippedVillages")) {
            if (element instanceof LongTag value) {
                state.skippedVillages.add(value.longValue());
            }
        }
        return state;
    }

    private CompoundTag toNbt(RegistryOps<Tag> registries) {
        CompoundTag nbt = new CompoundTag();
        ListTag list = new ListTag();
        for (Map.Entry<Long, VillageRecord> entry : villages.entrySet()) {
            CompoundTag e = new CompoundTag();
            e.putLong("Key", entry.getKey());
            e.put("Record", entry.getValue().toNbt(registries));
            list.add(e);
        }
        nbt.put("Villages", list);

        ListTag markedList = new ListTag();
        for (long key : markedVillages) {
            markedList.add(LongTag.valueOf(key));
        }
        nbt.put("MarkedVillages", markedList);

        ListTag skippedList = new ListTag();
        for (long key : skippedVillages) {
            skippedList.add(LongTag.valueOf(key));
        }
        nbt.put("SkippedVillages", skippedList);

        nbt.putInt(DATA_VERSION_KEY, DataFix.currentVersion());
        return nbt;
    }
}
