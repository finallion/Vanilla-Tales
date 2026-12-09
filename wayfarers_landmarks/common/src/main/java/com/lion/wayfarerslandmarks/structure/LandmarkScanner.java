package com.lion.wayfarerslandmarks.structure;

import com.lion.wayfarerslandmarks.access.HeldStacksAccess;
import com.lion.wayfarerslandmarks.mixin.LootableContainerAccessor;
import com.lion.wayfarerslandmarks.util.ReadableNames;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.random.Weighted;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecartContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSpawnOverride;
import net.minecraft.world.phys.AABB;

/// Scans structure pieces for hint positions once each piece's chunks are loaded, and caches the result in memory.
public final class LandmarkScanner {
    private static final int MAX_CACHE_ENTRIES = 256;

    /// Keyed by world so a second world never reuses a stale structure key. Only the server tick thread touches this.
    private static final Map<ServerLevel, Map<String, LandmarkRecord>> CACHE = new WeakHashMap<>();

    private static Map<String, LandmarkRecord> cacheFor(ServerLevel world) {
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

    /// Scans the pieces that are loaded now; later calls pick up the rest as their chunks load.
    public static LandmarkRecord scan(ServerLevel world, LandmarkSite site) {
        LandmarkRecord record = cacheFor(world).computeIfAbsent(site.key(), key -> new LandmarkRecord(site.id()));
        List<BoundingBox> boxes = site.boxes();
        for (int i = 0; i < boxes.size(); i++) {
            if (record.scannedPieces.contains(i)) {
                continue;
            }

            BoundingBox box = boxes.get(i);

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

    /// Live count of cached positions that still hold a block of the given kind; unloaded ones keep counting.
    public static int countPresent(ServerLevel world, Set<Long> positions, Predicate<BlockState> stillThere) {
        int present = 0;
        for (long packed : positions) {
            BlockPos pos = BlockPos.of(packed);

            if (!isChunkLoadedAt(world, pos) || stillThere.test(world.getBlockState(pos))) {
                present++;
            }
        }
        return present;
    }

    /// Chest minecarts hold their loot as entities, not as block entities.
    private static void refreshLootCarts(ServerLevel world, BoundingBox bounds, LandmarkRecord record) {
        for (AbstractMinecartContainer cart : world.getEntitiesOfClass(AbstractMinecartContainer.class, AABB.of(bounds), cart -> true)) {
            if (record.lootedCarts.contains(cart.getUUID()) || record.unlootedCarts.containsKey(cart.getUUID())) {
                continue;
            }

            if (cart.getContainerLootTable() != null) {
                record.unlootedCarts.put(cart.getUUID(), cart.blockPosition().asLong());
            } else {
                record.lootedCarts.add(cart.getUUID());
            }
        }
        Iterator<Map.Entry<UUID, Long>> it = record.unlootedCarts.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Long> entry = it.next();
            boolean looted;

            if (world.getEntity(entry.getKey()) instanceof AbstractMinecartContainer cart && !cart.isRemoved()) {
                entry.setValue(cart.blockPosition().asLong());
                looted = cart.getContainerLootTable() == null;
            } else {
                // A cart missing where entities are loaded was broken; elsewhere it is only unloaded.
                BlockPos lastPos = BlockPos.of(entry.getValue());
                looted = world.areEntitiesLoaded(ChunkPos.pack(lastPos)) && world.isPositionEntityTicking(lastPos);
            }

            if (looted) {
                it.remove();
                record.lootedCarts.add(entry.getKey());
            }
        }
    }

    public static int countHiddenUnlooted(ServerLevel world, LandmarkRecord record) {
        int hidden = 0;
        for (long pos : record.hiddenContainerPositions) {
            BlockPos blockPos = BlockPos.of(pos);

            if (record.lootPositions.contains(pos) && hasLootTable(world, blockPos) && allNeighboursOpaque(world, blockPos)) {
                hidden++;
            }
        }
        return hidden;
    }

    /// Live count of the cached loot positions that still have a loot table, evaluated at display time.
    public static int countUnlooted(ServerLevel world, LandmarkRecord record) {
        int unlooted = 0;
        for (long pos : record.lootPositions) {
            BlockPos blockPos = BlockPos.of(pos);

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
                BlockPos pos = BlockPos.of(stack.pop());
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            if (dx == 0 && dy == 0 && dz == 0) {
                                continue;
                            }

                            long neighbour = pos.offset(dx, dy, dz).asLong();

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

    private static void scanPiece(ServerLevel world, BoundingBox box, LandmarkRecord record) {
        for (BlockPos pos : (Iterable<BlockPos>) BlockPos.betweenClosedStream(box)::iterator) {
            BlockState state = world.getBlockState(pos);
            Block block = state.getBlock();
            BlockEntity blockEntity = world.getBlockEntity(pos);

            if (blockEntity instanceof RandomizableContainerBlockEntity container) {
                scanContainer(world, pos, container, record);
            } else if (blockEntity instanceof SpawnerBlockEntity spawner) {
                record.spawnerPositions.add(pos.asLong());
                addSpawnerTypes(world, spawner, record);
            }

            if (state.is(LandmarkTags.TRAPS)) {
                record.trapPositions.add(pos.asLong());
            } else if (block instanceof BasePressurePlateBlock && isNearDanger(world, pos)) {
                record.trapPositions.add(pos.asLong());
            } else if (block == Blocks.TRIPWIRE || block == Blocks.REDSTONE_WIRE) {
                record.trapConnectorPositions.add(pos.asLong());
            }

            if (state.is(LandmarkTags.REDSTONE_HINTS)) {
                record.redstonePositions.add(pos.asLong());
            }

            if (block == Blocks.SUSPICIOUS_SAND || block == Blocks.SUSPICIOUS_GRAVEL) {
                record.archaeologyPositions.add(pos.asLong());
            }
        }
    }

    /// A dispenser or dropper is a trap, never loot, even while its jungle-temple loot table has not fired yet.
    private static void scanContainer(
            ServerLevel world,
            BlockPos pos,
            RandomizableContainerBlockEntity container,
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
            if (stack.is(Items.ARROW)) {
                return true;
            }
        }
        return false;
    }

    /// Never reads a neighbour outside the scanned piece box before checking its chunk is loaded.
    private static boolean isNearDanger(ServerLevel world, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            BlockPos neighbour = pos.relative(direction);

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

    private static boolean allNeighboursOpaque(ServerLevel world, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            BlockPos neighbour = pos.relative(direction);

            if (!isChunkLoadedAt(world, neighbour)) {
                return false;
            }

            if (!world.getBlockState(neighbour).isSolidRender()) {
                return false;
            }
        }
        return true;
    }

    private static boolean hasLootTable(ServerLevel world, BlockPos pos) {
        if (!isChunkLoadedAt(world, pos)) {
            return false;
        }

        BlockEntity blockEntity = world.getBlockEntity(pos);

        if (!(blockEntity instanceof RandomizableContainerBlockEntity container)) {
            return false;
        }

        return ((LootableContainerAccessor) container).wayfarersLandmarks$getLootTable() != null;
    }

    /// Reads the entity ids a spawner may spawn from its saved NBT, without touching its private fields.
    private static void addSpawnerTypes(ServerLevel world, SpawnerBlockEntity spawner, LandmarkRecord record) {
        CompoundTag nbt = spawner.saveWithoutMetadata(world.registryAccess());
        CompoundTag spawnData = nbt.getCompoundOrEmpty("SpawnData");
        addEntityId(spawnData.getCompoundOrEmpty("entity"), record);
        ListTag potentials = nbt.getListOrEmpty("SpawnPotentials");
        for (int i = 0; i < potentials.size(); i++) {
            CompoundTag entity = potentials.getCompoundOrEmpty(i).getCompoundOrEmpty("data").getCompoundOrEmpty("entity");
            addEntityId(entity, record);
        }
    }

    private static void addEntityId(CompoundTag entityNbt, LandmarkRecord record) {
        if (!entityNbt.contains("id")) {
            return;
        }

        Identifier id = Identifier.tryParse(entityNbt.getStringOr("id", ""));

        if (id != null) {
            record.monsterTypes.add(id);
        }
    }

    private static void addSpawnOverrides(Structure structure, LandmarkRecord record) {
        StructureSpawnOverride spawns = structure.spawnOverrides().get(MobCategory.MONSTER);

        if (spawns == null) {
            return;
        }

        for (Weighted<MobSpawnSettings.SpawnerData> entry : spawns.spawns().unwrap()) {
            record.monsterTypes.add(BuiltInRegistries.ENTITY_TYPE.getKey(entry.value().type()));
        }
    }

    private static String detectBiomeCategory(ServerLevel world, BlockPos pos) {
        var biomeEntry = world.getBiome(pos);
        for (Map.Entry<TagKey<Biome>, String> category : ICON_TAGS) {
            if (biomeEntry.is(category.getKey())) {
                return category.getValue();
            }
        }

        for (Map.Entry<TagKey<Biome>, String> category : CATEGORY_TAGS) {
            if (biomeEntry.is(category.getKey())) {
                return category.getValue();
            }
        }
        Identifier biomeId = biomeEntry.unwrapKey().map(ResourceKey::identifier).orElse(null);
        return biomeId == null ? "unknown" : ReadableNames.titleCase(biomeId.getPath());
    }

    private static List<Map.Entry<TagKey<Biome>, String>> iconTags(String... categories) {
        return Arrays.stream(categories)
                .map(category -> Map.entry(
                        TagKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath("wayfarers_landmarks", "icon/" + category)),
                        category
                ))
                .toList();
    }

    /// The holder level alone passes while a chunk still generates; only a finished chunk is safe to read.
    private static boolean isChunkLoadedAt(ServerLevel world, BlockPos pos) {
        return world.getChunkSource().getChunkNow(
                SectionPos.blockToSectionCoord(pos.getX()),
                SectionPos.blockToSectionCoord(pos.getZ())
        ) != null;
    }

    private static boolean isBoxLoaded(ServerLevel world, BoundingBox box) {
        int minChunkX = SectionPos.blockToSectionCoord(box.minX());
        int maxChunkX = SectionPos.blockToSectionCoord(box.maxX());
        int minChunkZ = SectionPos.blockToSectionCoord(box.minZ());
        int maxChunkZ = SectionPos.blockToSectionCoord(box.maxZ());
        for (int x = minChunkX; x <= maxChunkX; x++) {
            for (int z = minChunkZ; z <= maxChunkZ; z++) {
                if (world.getChunkSource().getChunkNow(x, z) == null) {
                    return false;
                }
            }
        }
        return true;
    }
}
