package com.lion.zombiesieges.siege;

import com.lion.zombiesieges.config.ZombieSiegesConfig;
import com.lion.zombiesieges.mixin.MobEntityAccessor;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateType;
import net.minecraft.world.World;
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
                    manager -> manager.writeNbt(new NbtCompound(), context.getWorldOrThrow().getRegistryManager())),
            null);
    private static final int[] CENTER_SEARCH_RADII = {128, 64};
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
        if (stopped > 0) markDirty();
        return stopped;
    }

    /// Runs only in the overworld and only when world time advanced.
    public static void onWorldTick(ServerWorld world) {
        if (world.getRegistryKey() != World.OVERWORLD) return;
        long time = world.getTime();
        Long last = lastTickTime.put(world, time);
        if (last != null && last == time) return;
        tickOverworld(world);
    }

    private static void tickOverworld(ServerWorld overworld) {
        SiegeManager manager = overworld.getPersistentStateManager().get(TYPE);
        if (manager == null) return;
        if (manager.sieges.isEmpty() && manager.strandedZombies.isEmpty()) return;
        manager.tick(overworld);
    }

    private void tick(ServerWorld overworld) {
        if (!sieges.isEmpty()) {
            ZombieSiegesConfig config = ZombieSiegesConfig.get();
            markDirty();
            List<Siege> finished = new ArrayList<>();
            for (Siege siege : List.copyOf(sieges)) {
                if (siege.tick(overworld, config)) finished.add(siege);
            }
            for (Siege siege : finished) strandedZombies.addAll(siege.collectStranded());
            sieges.removeAll(finished);
        }
        clearStrandedPersistence(overworld);
    }

    /// A stranded zombie's siege is gone; drop its persistence once its chunk loads again.
    private void clearStrandedPersistence(ServerWorld overworld) {
        if (strandedZombies.isEmpty()) return;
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
        if (changed) markDirty();
    }

    public static BlockPos findCenter(ServerWorld overworld, BlockPos anchor) {
        for (int radius : CENTER_SEARCH_RADII) {
            if (!allChunksLoaded(overworld, anchor, radius)) continue;
            return overworld.getPointOfInterestStorage()
                    .getNearestPosition(entry -> entry.matchesKey(PointOfInterestTypes.MEETING), anchor,
                            radius, PointOfInterestStorage.OccupationStatus.ANY)
                    .orElse(anchor);
        }
        return anchor;
    }

    /// Matches the chunk ring PointOfInterestStorage#getInSquare scans around the centre chunk.
    private static boolean allChunksLoaded(ServerWorld world, BlockPos center, int radius) {
        int centerChunkX = ChunkSectionPos.getSectionCoord(center.getX());
        int centerChunkZ = ChunkSectionPos.getSectionCoord(center.getZ());
        int ringRadius = Math.floorDiv(radius, 16) + 1;
        for (int x = centerChunkX - ringRadius; x <= centerChunkX + ringRadius; x++) {
            for (int z = centerChunkZ - ringRadius; z <= centerChunkZ + ringRadius; z++) {
                if (!world.isChunkLoaded(x, z)) return false;
            }
        }
        return true;
    }

    public static BlockPos findOrigin(ServerWorld overworld, BlockPos anchor) {
        for (int i = 0; i < ORIGIN_ATTEMPTS; i++) {
            float angle = overworld.random.nextFloat() * (float) (Math.PI * 2);
            int x = anchor.getX() + MathHelper.floor(MathHelper.cos(angle) * ORIGIN_DISTANCE);
            int z = anchor.getZ() + MathHelper.floor(MathHelper.sin(angle) * ORIGIN_DISTANCE);
            BlockPos candidate = new BlockPos(x, anchor.getY(), z);
            if (Siege.hasSpawnVector(overworld, candidate)) return candidate;
        }
        return null;
    }

    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registryLookup) {
        NbtList list = new NbtList();
        for (Siege siege : sieges) list.add(siege.writeNbt(new NbtCompound()));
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
