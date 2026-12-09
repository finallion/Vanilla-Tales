package com.lion.zombiesieges.siege;

import com.lion.zombiesieges.config.ZombieSiegesConfig;
import com.lion.zombiesieges.mixin.MobEntityAccessor;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.registry.tag.StructureTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateType;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.poi.PointOfInterest;
import net.minecraft.world.poi.PointOfInterestStorage;
import net.minecraft.world.poi.PointOfInterestTypes;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

public final class SiegeManager extends PersistentState {
    public static final String ID = "zombie_sieges";
    private static final PersistentStateType<SiegeManager> TYPE = new PersistentStateType<>(
            ID,
            context -> new SiegeManager(),
            context -> NbtCompound.CODEC.xmap(
                    nbt -> SiegeManager.fromNbt(nbt, context.getWorldOrThrow().getRegistryManager()),
                    manager -> manager.writeNbt(new NbtCompound(), context.getWorldOrThrow().getRegistryManager())
            ),
            null
    );
    private static final int ORIGIN_DISTANCE = 32;
    private static final int ORIGIN_ATTEMPTS = 10;

    private static final Map<ServerWorld, Long> lastTickTime = new WeakHashMap<>();

    private final List<Siege> sieges = new ArrayList<>();
    private final Set<UUID> strandedZombies = new LinkedHashSet<>();

    public static SiegeManager get(ServerWorld world) {
        ServerWorld overworld = world.getServer().getOverworld();
        return overworld.getPersistentStateManager().getOrCreate(TYPE);
    }

    public void startSiege(ServerWorld overworld, BlockPos center, BlockPos origin) {
        sieges.add(Siege.start(overworld, center, origin, ZombieSiegesConfig.get()));
        markDirty();
    }

    public int stopAll(ServerWorld overworld) {
        int stopped = sieges.size();
        for (Siege siege : List.copyOf(sieges)) {
            strandedZombies.addAll(siege.forceStop(overworld));
        }
        sieges.clear();

        if (stopped > 0) {
            markDirty();
        }

        return stopped;
    }

    /// Runs only in the overworld and only when world time advanced.
    public static void onWorldTick(ServerWorld world) {
        if (world.getRegistryKey() != World.OVERWORLD) {
            return;
        }

        long time = world.getTime();
        Long last = lastTickTime.put(world, time);

        if (last != null && last == time) {
            return;
        }

        tickOverworld(world);
    }

    private static void tickOverworld(ServerWorld overworld) {
        SiegeManager manager = overworld.getPersistentStateManager().get(TYPE);

        if (manager == null) {
            return;
        }

        if (manager.sieges.isEmpty() && manager.strandedZombies.isEmpty()) {
            return;
        }

        manager.tick(overworld);
    }

    private void tick(ServerWorld overworld) {
        if (!sieges.isEmpty()) {
            ZombieSiegesConfig config = ZombieSiegesConfig.get();
            markDirty();
            List<Siege> finished = new ArrayList<>();
            for (Siege siege : List.copyOf(sieges)) {
                if (siege.tick(overworld, config)) {
                    finished.add(siege);
                }
            }
            for (Siege siege : finished) {
                strandedZombies.addAll(siege.collectStranded());
            }
            sieges.removeAll(finished);
        }

        clearStrandedPersistence(overworld);
    }

    /// A stranded zombie's siege is gone; drop its persistence once its chunk loads again.
    private void clearStrandedPersistence(ServerWorld overworld) {
        if (strandedZombies.isEmpty()) {
            return;
        }

        boolean changed = false;
        Iterator<UUID> iterator = strandedZombies.iterator();
        while (iterator.hasNext()) {
            Entity entity = overworld.getEntity(iterator.next());

            if (entity instanceof MobEntity mob) {
                ((MobEntityAccessor) mob).zombiesieges$setPersistent(false);
                iterator.remove();
                changed = true;
            }
        }

        if (changed) {
            markDirty();
        }
    }

    /// Returns the nearest bell of the anchor's village, or the anchor when there is none.
    public static BlockPos findCenter(ServerWorld overworld, BlockPos anchor) {
        StructureStart village = findVillage(overworld, anchor);

        if (village == null) {
            return anchor;
        }

        BlockBox box = village.getBoundingBox();
        BlockPos nearest = anchor;
        double nearestSq = Double.MAX_VALUE;
        for (int chunkX = box.getMinX() >> 4; chunkX <= box.getMaxX() >> 4; chunkX++) {
            for (int chunkZ = box.getMinZ() >> 4; chunkZ <= box.getMaxZ() >> 4; chunkZ++) {
                if (overworld.getChunkManager().getWorldChunk(chunkX, chunkZ) == null) {
                    continue;
                }

                for (PointOfInterest poi : (Iterable<PointOfInterest>) overworld.getPointOfInterestStorage().getInChunk(
                        entry -> entry.matchesKey(PointOfInterestTypes.MEETING),
                        new ChunkPos(chunkX, chunkZ),
                        PointOfInterestStorage.OccupationStatus.ANY
                )::iterator) {
                    double distanceSq = poi.getPos().getSquaredDistance(anchor);

                    if (box.contains(poi.getPos()) && distanceSq < nearestSq) {
                        nearest = poi.getPos();
                        nearestSq = distanceSq;
                    }
                }
            }
        }
        return nearest;
    }

    /// Ignores Y and loads no chunk.
    static StructureStart findVillage(ServerWorld world, BlockPos pos) {
        ChunkPos chunk = new ChunkPos(pos);

        if (world.getChunkManager().getWorldChunk(chunk.x, chunk.z) == null) {
            return null;
        }

        Registry<Structure> structures = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE);
        for (StructureStart start : world.getStructureAccessor().getStructureStarts(
                chunk,
                structure -> structures.getEntry(structure).isIn(StructureTags.VILLAGE)
        )) {
            BlockBox box = start.getBoundingBox();

            if (pos.getX() >= box.getMinX() && pos.getX() <= box.getMaxX()
                    && pos.getZ() >= box.getMinZ() && pos.getZ() <= box.getMaxZ()) {
                return start;
            }
        }
        return null;
    }

    public static BlockPos findOrigin(ServerWorld overworld, BlockPos anchor) {
        for (int i = 0; i < ORIGIN_ATTEMPTS; i++) {
            float angle = overworld.random.nextFloat() * (float) (Math.PI * 2);
            int x = anchor.getX() + MathHelper.floor(MathHelper.cos(angle) * ORIGIN_DISTANCE);
            int z = anchor.getZ() + MathHelper.floor(MathHelper.sin(angle) * ORIGIN_DISTANCE);
            BlockPos candidate = new BlockPos(x, anchor.getY(), z);

            if (Siege.hasSpawnVector(overworld, candidate)) {
                return candidate;
            }
        }
        return null;
    }

    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registryLookup) {
        NbtList list = new NbtList();
        for (Siege siege : sieges) {
            list.add(siege.writeNbt(new NbtCompound()));
        }
        nbt.put("Sieges", list);
        NbtList strandedList = new NbtList();
        for (UUID uuid : strandedZombies) {
            NbtCompound entry = new NbtCompound();
            entry.put("Id", Uuids.INT_STREAM_CODEC, uuid);
            strandedList.add(entry);
        }
        nbt.put("StrandedZombies", strandedList);
        return nbt;
    }

    public static SiegeManager fromNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registryLookup) {
        SiegeManager manager = new SiegeManager();
        NbtList list = nbt.getListOrEmpty("Sieges");
        for (int i = 0; i < list.size(); i++) {
            manager.sieges.add(Siege.fromNbt(list.getCompoundOrEmpty(i)));
        }
        NbtList strandedList = nbt.getListOrEmpty("StrandedZombies");
        for (int i = 0; i < strandedList.size(); i++) {
            NbtCompound entry = strandedList.getCompoundOrEmpty(i);
            Optional<UUID> id = entry.get("Id", Uuids.INT_STREAM_CODEC);
            id.ifPresent(manager.strandedZombies::add);
        }
        return manager;
    }
}
