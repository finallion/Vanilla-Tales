package com.lion.wayfarerslandmarks.structure;

import com.lion.wayfarerslandmarks.access.HeldStacksAccess;
import com.lion.wayfarerslandmarks.mixin.LootableContainerAccessor;
import com.lion.wayfarerslandmarks.util.ReadableNames;
import net.minecraft.block.AbstractPressurePlateBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.DispenserBlockEntity;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.block.entity.MobSpawnerBlockEntity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.vehicle.StorageMinecartEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.collection.Weighted;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.StructureSpawns;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.SpawnSettings;
import net.minecraft.world.gen.structure.Structure;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Predicate;

public final class LandmarkScanner {
    private static final int MAX_CACHE_ENTRIES = 256;

    /// Keys are worlds. Only the server thread touches this map.
    private static final Map<ServerWorld, Map<String, LandmarkRecord>> CACHE = new WeakHashMap<>();

    private static Map<String, LandmarkRecord> cacheFor(ServerWorld world) {
        return CACHE.computeIfAbsent(world, w -> new LinkedHashMap<>(32, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, LandmarkRecord> eldest) {
                return size() > MAX_CACHE_ENTRIES;
            }
        });
    }

    /// The first matching tag wins, so the order counts.
    private static final List<Map.Entry<TagKey<Biome>, String>> ICON_TAGS = iconTags(
            "nether",
            "the_end",
            "mushroom",
            "deep_ocean",
            "ocean",
            "snowy",
            "river",
            "beach",
            "desert",
            "badlands",
            "jungle",
            "swamp",
            "cherry",
            "savanna",
            "taiga",
            "forest",
            "mountains",
            "hills"
    );

    private static final List<Map.Entry<TagKey<Biome>, String>> CATEGORY_TAGS = List.of(
            Map.entry(BiomeTags.IS_NETHER, "nether"),
            Map.entry(BiomeTags.IS_END, "the_end"),
            Map.entry(BiomeTags.IS_DEEP_OCEAN, "deep_ocean"),
            Map.entry(BiomeTags.IS_OCEAN, "ocean"),
            Map.entry(BiomeTags.IS_BEACH, "beach"),
            Map.entry(BiomeTags.IS_RIVER, "river"),
            Map.entry(BiomeTags.IS_BADLANDS, "badlands"),
            Map.entry(BiomeTags.IS_JUNGLE, "jungle"),
            Map.entry(BiomeTags.IS_TAIGA, "taiga"),
            Map.entry(BiomeTags.IS_SAVANNA, "savanna"),
            Map.entry(BiomeTags.IS_FOREST, "forest"),
            Map.entry(BiomeTags.IS_MOUNTAIN, "mountains"),
            Map.entry(BiomeTags.IS_HILL, "hills")
    );

    private LandmarkScanner() {}

    public static LandmarkRecord scan(ServerWorld world, LandmarkSite site) {
        LandmarkRecord record = cacheFor(world).computeIfAbsent(site.key(), key -> new LandmarkRecord(site.id()));
        List<BlockBox> boxes = site.boxes();
        for (int i = 0; i < boxes.size(); i++) {
            if (record.scannedPieces.contains(i)) {
                continue;
            }

            BlockBox box = boxes.get(i);

            if (!isBoxLoaded(world, box)) {
                continue;
            }

            scanPiece(world, box, record);
            record.scannedPieces.add(i);
        }

        if (record.biomeCategory == null) {
            BlockPos center = site.bounds().getCenter();

            if (isChunkLoadedAt(world, center)) {
                record.biomeCategory = detectBiomeCategory(world, center);
            }
        }

        if (!record.spawnOverridesAdded && site.structure() != null) {
            addSpawnOverrides(site.structure(), record);
            record.spawnOverridesAdded = true;
        }

        if (site.structure() != null) {
            refreshLootCarts(world, site.bounds(), record);
        }

        return record;
    }

    public static int countPresent(ServerWorld world, Set<Long> positions, Predicate<BlockState> stillThere) {
        int present = 0;
        for (long packed : positions) {
            BlockPos pos = BlockPos.fromLong(packed);

            if (!isChunkLoadedAt(world, pos) || stillThere.test(world.getBlockState(pos))) {
                present++;
            }
        }
        return present;
    }

    /// Chest minecarts hold their loot as entities, not as block entities.
    private static void refreshLootCarts(ServerWorld world, BlockBox bounds, LandmarkRecord record) {
        for (StorageMinecartEntity cart : world.getEntitiesByClass(StorageMinecartEntity.class, Box.from(bounds), cart -> true)) {
            if (record.lootedCarts.contains(cart.getUuid()) || record.unlootedCarts.containsKey(cart.getUuid())) {
                continue;
            }

            if (cart.getLootTable() != null) {
                record.unlootedCarts.put(cart.getUuid(), cart.getBlockPos().asLong());
            } else {
                record.lootedCarts.add(cart.getUuid());
            }
        }
        Iterator<Map.Entry<UUID, Long>> it = record.unlootedCarts.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Long> entry = it.next();
            boolean looted;

            if (world.getEntity(entry.getKey()) instanceof StorageMinecartEntity cart && !cart.isRemoved()) {
                entry.setValue(cart.getBlockPos().asLong());
                looted = cart.getLootTable() == null;
            } else {
                // A missing cart is broken only where entities are loaded.
                BlockPos lastPos = BlockPos.fromLong(entry.getValue());
                looted = world.isChunkLoaded(ChunkPos.toLong(lastPos)) && world.shouldTickEntityAt(lastPos);
            }

            if (looted) {
                it.remove();
                record.lootedCarts.add(entry.getKey());
            }
        }
    }

    public static int countHiddenUnlooted(ServerWorld world, LandmarkRecord record) {
        int hidden = 0;
        for (long pos : record.hiddenContainerPositions) {
            BlockPos blockPos = BlockPos.fromLong(pos);

            if (record.lootPositions.contains(pos) && hasLootTable(world, blockPos) && allNeighboursOpaque(world, blockPos)) {
                hidden++;
            }
        }
        return hidden;
    }

    public static int countUnlooted(ServerWorld world, LandmarkRecord record) {
        int unlooted = 0;
        for (long pos : record.lootPositions) {
            BlockPos blockPos = BlockPos.fromLong(pos);

            if (!isChunkLoadedAt(world, blockPos) || hasLootTable(world, blockPos)) {
                unlooted++;
            }
        }
        return unlooted;
    }

    /// Counts mechanisms, not blocks: tripwire and redstone dust link trap blocks into one trap.
    public static int countTrapClusters(LandmarkRecord record) {
        Set<Long> remaining = new HashSet<>(record.trapPositions);
        Set<Long> visitedConnectors = new HashSet<>();
        int clusters = 0;
        Deque<Long> stack = new ArrayDeque<>();
        while (!remaining.isEmpty()) {
            long seed = remaining.iterator().next();
            remaining.remove(seed);
            stack.push(seed);
            while (!stack.isEmpty()) {
                BlockPos pos = BlockPos.fromLong(stack.pop());
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            if (dx == 0 && dy == 0 && dz == 0) {
                                continue;
                            }

                            long neighbour = pos.add(dx, dy, dz).asLong();

                            if (remaining.remove(neighbour)) {
                                stack.push(neighbour);
                            } else if (record.trapConnectorPositions.contains(neighbour) && visitedConnectors.add(neighbour)) {
                                stack.push(neighbour);
                            }
                        }
                    }
                }
            }
            clusters++;
        }
        return clusters;
    }

    private static void scanPiece(ServerWorld world, BlockBox box, LandmarkRecord record) {
        for (BlockPos pos : (Iterable<BlockPos>) BlockPos.stream(box)::iterator) {
            BlockState state = world.getBlockState(pos);
            Block block = state.getBlock();
            BlockEntity blockEntity = world.getBlockEntity(pos);

            if (blockEntity instanceof LootableContainerBlockEntity container) {
                scanContainer(world, pos, container, record);
            } else if (blockEntity instanceof MobSpawnerBlockEntity spawner) {
                record.spawnerPositions.add(pos.asLong());
                addSpawnerTypes(world, spawner, record);
            }

            if (state.isIn(LandmarkTags.TRAPS)) {
                record.trapPositions.add(pos.asLong());
            } else if (block instanceof AbstractPressurePlateBlock && isNearDanger(world, pos)) {
                record.trapPositions.add(pos.asLong());
            } else if (block == Blocks.TRIPWIRE || block == Blocks.REDSTONE_WIRE) {
                record.trapConnectorPositions.add(pos.asLong());
            }

            if (state.isIn(LandmarkTags.REDSTONE_HINTS)) {
                record.redstonePositions.add(pos.asLong());
            }

            if (block == Blocks.SUSPICIOUS_SAND || block == Blocks.SUSPICIOUS_GRAVEL) {
                record.archaeologyPositions.add(pos.asLong());
            }
        }
    }

    /// A dispenser or dropper is a trap, never loot, even while its jungle-temple loot table has not fired yet.
    private static void scanContainer(
            ServerWorld world,
            BlockPos pos,
            LootableContainerBlockEntity container,
            LandmarkRecord record
    ) {
        LootableContainerAccessor accessor = (LootableContainerAccessor) container;
        boolean hasLootTable = accessor.wayfarersLandmarks$getLootTable() != null;

        if (container instanceof DispenserBlockEntity dispenser) {
            if (hasLootTable || hasArrow((HeldStacksAccess) dispenser)) {
                record.trapPositions.add(pos.asLong());
            }
        } else if (container instanceof ChestBlockEntity) {
            record.lootPositions.add(pos.asLong());
        } else if (hasLootTable) {
            record.lootPositions.add(pos.asLong());
        }

        if (allNeighboursOpaque(world, pos)) {
            record.hiddenContainerPositions.add(pos.asLong());
        }
    }

    private static boolean hasArrow(HeldStacksAccess heldStacks) {
        for (ItemStack stack : heldStacks.wayfarersLandmarks$getInvStackList()) {
            if (stack.isOf(Items.ARROW)) {
                return true;
            }
        }
        return false;
    }

    /// Check the neighbour chunk before reading its block state.
    private static boolean isNearDanger(ServerWorld world, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            BlockPos neighbour = pos.offset(direction);

            if (!isChunkLoadedAt(world, neighbour)) {
                continue;
            }

            Block block = world.getBlockState(neighbour).getBlock();

            if (block == Blocks.TNT || block == Blocks.DISPENSER) {
                return true;
            }
        }
        return false;
    }

    private static boolean allNeighboursOpaque(ServerWorld world, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            BlockPos neighbour = pos.offset(direction);

            if (!isChunkLoadedAt(world, neighbour)) {
                return false;
            }

            if (!world.getBlockState(neighbour).isOpaqueFullCube()) {
                return false;
            }
        }
        return true;
    }

    private static boolean hasLootTable(ServerWorld world, BlockPos pos) {
        if (!isChunkLoadedAt(world, pos)) {
            return false;
        }

        BlockEntity blockEntity = world.getBlockEntity(pos);

        if (!(blockEntity instanceof LootableContainerBlockEntity container)) {
            return false;
        }

        return ((LootableContainerAccessor) container).wayfarersLandmarks$getLootTable() != null;
    }

    private static void addSpawnerTypes(ServerWorld world, MobSpawnerBlockEntity spawner, LandmarkRecord record) {
        NbtCompound nbt = spawner.createNbt(world.getRegistryManager());
        NbtCompound spawnData = nbt.getCompoundOrEmpty("SpawnData");
        addEntityId(spawnData.getCompoundOrEmpty("entity"), record);
        NbtList potentials = nbt.getListOrEmpty("SpawnPotentials");
        for (int i = 0; i < potentials.size(); i++) {
            NbtCompound entity = potentials.getCompoundOrEmpty(i).getCompoundOrEmpty("data").getCompoundOrEmpty("entity");
            addEntityId(entity, record);
        }
    }

    private static void addEntityId(NbtCompound entityNbt, LandmarkRecord record) {
        if (!entityNbt.contains("id")) {
            return;
        }

        Identifier id = Identifier.tryParse(entityNbt.getString("id", ""));

        if (id != null) {
            record.monsterTypes.add(id);
        }
    }

    private static void addSpawnOverrides(Structure structure, LandmarkRecord record) {
        StructureSpawns spawns = structure.getStructureSpawns().get(SpawnGroup.MONSTER);

        if (spawns == null) {
            return;
        }

        for (Weighted<SpawnSettings.SpawnEntry> entry : spawns.spawns().getEntries()) {
            record.monsterTypes.add(Registries.ENTITY_TYPE.getId(entry.value().type()));
        }
    }

    private static String detectBiomeCategory(ServerWorld world, BlockPos pos) {
        var biomeEntry = world.getBiome(pos);
        for (Map.Entry<TagKey<Biome>, String> category : ICON_TAGS) {
            if (biomeEntry.isIn(category.getKey())) {
                return category.getValue();
            }
        }

        for (Map.Entry<TagKey<Biome>, String> category : CATEGORY_TAGS) {
            if (biomeEntry.isIn(category.getKey())) {
                return category.getValue();
            }
        }
        Identifier biomeId = biomeEntry.getKey().map(RegistryKey::getValue).orElse(null);
        return biomeId == null ? "unknown" : ReadableNames.titleCase(biomeId.getPath());
    }

    private static List<Map.Entry<TagKey<Biome>, String>> iconTags(String... categories) {
        return Arrays.stream(categories)
                .map(category -> Map.entry(
                        TagKey.of(RegistryKeys.BIOME, Identifier.of("wayfarers_landmarks", "icon/" + category)),
                        category
                ))
                .toList();
    }

    /// The holder level alone passes while a chunk still generates; only a finished chunk is safe to read.
    private static boolean isChunkLoadedAt(ServerWorld world, BlockPos pos) {
        return world.getChunkManager().getWorldChunk(
                ChunkSectionPos.getSectionCoord(pos.getX()),
                ChunkSectionPos.getSectionCoord(pos.getZ())
        ) != null;
    }

    private static boolean isBoxLoaded(ServerWorld world, BlockBox box) {
        int minChunkX = ChunkSectionPos.getSectionCoord(box.getMinX());
        int maxChunkX = ChunkSectionPos.getSectionCoord(box.getMaxX());
        int minChunkZ = ChunkSectionPos.getSectionCoord(box.getMinZ());
        int maxChunkZ = ChunkSectionPos.getSectionCoord(box.getMaxZ());
        for (int x = minChunkX; x <= maxChunkX; x++) {
            for (int z = minChunkZ; z <= maxChunkZ; z++) {
                if (world.getChunkManager().getWorldChunk(x, z) == null) {
                    return false;
                }
            }
        }
        return true;
    }
}
