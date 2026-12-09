package com.lion.zombiesieges.siege;

import com.lion.zombiesieges.config.ZombieSiegesConfig;
import com.lion.zombiesieges.mixin.MobEntityAccessor;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

public final class SiegeManager extends SavedData {
    public static final String ID = "zombie_sieges";
    private static final SavedDataType<SiegeManager> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ID, ID),
            SiegeManager::new,
            CompoundTag.CODEC.xmap(SiegeManager::fromNbt, manager -> manager.writeNbt(new CompoundTag())),
            null
    );
    private static final int ORIGIN_DISTANCE = 32;
    private static final int ORIGIN_ATTEMPTS = 10;

    private static final Map<ServerLevel, Long> lastTickTime = new WeakHashMap<>();

    private final List<Siege> sieges = new ArrayList<>();
    private final Set<UUID> strandedZombies = new LinkedHashSet<>();

    public static SiegeManager get(ServerLevel world) {
        ServerLevel overworld = world.getServer().overworld();
        return LegacyStateFile.getOrCreate(overworld, TYPE, ID);
    }

    public void startSiege(ServerLevel overworld, BlockPos center, BlockPos origin) {
        sieges.add(Siege.start(overworld, center, origin, ZombieSiegesConfig.get()));
        setDirty();
    }

    public int stopAll(ServerLevel overworld) {
        int stopped = sieges.size();
        for (Siege siege : List.copyOf(sieges)) {
            strandedZombies.addAll(siege.forceStop(overworld));
        }
        sieges.clear();

        if (stopped > 0) {
            setDirty();
        }

        return stopped;
    }

    /// Runs only in the overworld and only when world time advanced.
    public static void onWorldTick(ServerLevel world) {
        if (world.dimension() != Level.OVERWORLD) {
            return;
        }

        long time = world.getGameTime();
        Long last = lastTickTime.put(world, time);

        if (last != null && last == time) {
            return;
        }

        tickOverworld(world);
    }

    private static void tickOverworld(ServerLevel overworld) {
        SiegeManager manager = LegacyStateFile.find(overworld, TYPE, ID);

        if (manager == null) {
            return;
        }

        if (manager.sieges.isEmpty() && manager.strandedZombies.isEmpty()) {
            return;
        }

        manager.tick(overworld);
    }

    private void tick(ServerLevel overworld) {
        if (!sieges.isEmpty()) {
            ZombieSiegesConfig config = ZombieSiegesConfig.get();
            setDirty();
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
    private void clearStrandedPersistence(ServerLevel overworld) {
        if (strandedZombies.isEmpty()) {
            return;
        }

        boolean changed = false;
        Iterator<UUID> iterator = strandedZombies.iterator();
        while (iterator.hasNext()) {
            Entity entity = overworld.getEntity(iterator.next());

            if (entity instanceof Mob mob) {
                ((MobEntityAccessor) mob).zombiesieges$setPersistent(false);
                iterator.remove();
                changed = true;
            }
        }

        if (changed) {
            setDirty();
        }
    }

    /// Returns the nearest bell of the anchor's village, or the anchor when there is none.
    public static BlockPos findCenter(ServerLevel overworld, BlockPos anchor) {
        StructureStart village = findVillage(overworld, anchor);

        if (village == null) {
            return anchor;
        }

        BoundingBox box = village.getBoundingBox();
        BlockPos nearest = anchor;
        double nearestSq = Double.MAX_VALUE;
        for (int chunkX = box.minX() >> 4; chunkX <= box.maxX() >> 4; chunkX++) {
            for (int chunkZ = box.minZ() >> 4; chunkZ <= box.maxZ() >> 4; chunkZ++) {
                if (overworld.getChunkSource().getChunkNow(chunkX, chunkZ) == null) {
                    continue;
                }

                for (PoiRecord poi : (Iterable<PoiRecord>) overworld.getPoiManager().getInChunk(
                        entry -> entry.is(PoiTypes.MEETING),
                        new ChunkPos(chunkX, chunkZ),
                        PoiManager.Occupancy.ANY
                )::iterator) {
                    double distanceSq = poi.getPos().distSqr(anchor);

                    if (box.isInside(poi.getPos()) && distanceSq < nearestSq) {
                        nearest = poi.getPos();
                        nearestSq = distanceSq;
                    }
                }
            }
        }
        return nearest;
    }

    /// Ignores Y and loads no chunk.
    static StructureStart findVillage(ServerLevel world, BlockPos pos) {
        int chunkX = pos.getX() >> 4;
        int chunkZ = pos.getZ() >> 4;

        if (world.getChunkSource().getChunkNow(chunkX, chunkZ) == null) {
            return null;
        }

        Registry<Structure> structures = world.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        for (StructureStart start : world.structureManager().startsForStructure(
                chunkX,
                chunkZ,
                structure -> structures.wrapAsHolder(structure).is(StructureTags.VILLAGE)
        )) {
            BoundingBox box = start.getBoundingBox();

            if (pos.getX() >= box.minX() && pos.getX() <= box.maxX()
                    && pos.getZ() >= box.minZ() && pos.getZ() <= box.maxZ()) {
                return start;
            }
        }
        return null;
    }

    public static BlockPos findOrigin(ServerLevel overworld, BlockPos anchor) {
        for (int i = 0; i < ORIGIN_ATTEMPTS; i++) {
            float angle = overworld.getRandom().nextFloat() * (float) (Math.PI * 2);
            int x = anchor.getX() + Mth.floor(Mth.cos(angle) * ORIGIN_DISTANCE);
            int z = anchor.getZ() + Mth.floor(Mth.sin(angle) * ORIGIN_DISTANCE);
            BlockPos candidate = new BlockPos(x, anchor.getY(), z);

            if (Siege.hasSpawnVector(overworld, candidate)) {
                return candidate;
            }
        }
        return null;
    }

    public CompoundTag writeNbt(CompoundTag nbt) {
        ListTag list = new ListTag();
        for (Siege siege : sieges) {
            list.add(siege.writeNbt(new CompoundTag()));
        }
        nbt.put("Sieges", list);
        ListTag strandedList = new ListTag();
        for (UUID uuid : strandedZombies) {
            CompoundTag entry = new CompoundTag();
            entry.store("Id", UUIDUtil.CODEC, uuid);
            strandedList.add(entry);
        }
        nbt.put("StrandedZombies", strandedList);
        return nbt;
    }

    public static SiegeManager fromNbt(CompoundTag nbt) {
        SiegeManager manager = new SiegeManager();
        ListTag list = nbt.getListOrEmpty("Sieges");
        for (int i = 0; i < list.size(); i++) {
            manager.sieges.add(Siege.fromNbt(list.getCompoundOrEmpty(i)));
        }
        ListTag strandedList = nbt.getListOrEmpty("StrandedZombies");
        for (int i = 0; i < strandedList.size(); i++) {
            CompoundTag entry = strandedList.getCompoundOrEmpty(i);
            Optional<UUID> id = entry.read("Id", UUIDUtil.CODEC);
            id.ifPresent(manager.strandedZombies::add);
        }
        return manager;
    }
}
