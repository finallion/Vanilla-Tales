package com.lion.ghostcrews.wreck;

import com.lion.ghostcrews.GhostCrews;
import com.lion.ghostcrews.access.GhostCrewDrownedAccess;
import com.lion.ghostcrews.advancement.Advancements;
import com.lion.ghostcrews.config.GhostCrewsConfig;
import com.lion.ghostcrews.mixin.LootableContainerAccessor;
import org.jetbrains.annotations.Nullable;

import it.unimi.dsi.fastutil.longs.LongSet;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.Drowned;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;

public final class WreckManager {
    private static final TagKey<Structure> WRECKS = TagKey.create(
            Registries.STRUCTURE,
            Identifier.fromNamespaceAndPath(GhostCrews.MOD_ID, "wrecks")
    );
    private static final int SIGN_LINE_CHARS = 15;
    private static final Map<ServerLevel, Long> LAST_TICK_TIMES = new WeakHashMap<>();

    private WreckManager() {}

    public static void tick(ServerLevel world) {
        long time = world.getGameTime();
        Long lastTime = LAST_TICK_TIMES.put(world, time);
        // Carpet /tick freeze holds world time still; skip the work rather than run it every tick.
        if (lastTime != null && lastTime == time) {
            return;
        }

        if (time % 100 != 0) {
            return;
        }

        List<? extends Player> players = List.copyOf(world.players());

        if (players.isEmpty()) {
            return;
        }

        GhostCrewsConfig config = GhostCrewsConfig.get();
        Predicate<Structure> isWreck = wreckPredicate(world);
        WreckState state = WreckState.get(world);
        int chunkRadius = config.spawnRange / 16 + 1;
        double activationRangeSq = (double) config.activationRange * config.activationRange;
        double spawnRangeSq = (double) config.spawnRange * config.spawnRange;
        Set<Long> processed = new HashSet<>();
        Set<Long> earlySpawned = new HashSet<>();

        for (Player player : players) {
            if (player.isSpectator()) {
                continue;
            }

            ChunkPos center = player.chunkPosition();
            forEachStructureStart(world, center, chunkRadius, isWreck, start -> {
                long key = ChunkPos.pack(start.getChunkPos().x(), start.getChunkPos().z());

                if (processed.contains(key)) {
                    return;
                }

                double distSq = distanceSq(wreckBox(start), player.position());

                if (distSq <= activationRangeSq) {
                    processed.add(key);
                    process(world, state, config, start, key);
                } else if (distSq <= spawnRangeSq && earlySpawned.add(key)) {
                    spawnFirstCrew(world, state, config, start, key);
                }
            });
        }
    }

    @Nullable
    public static StructureStart findNearestWreck(ServerLevel world, Vec3 pos, double range) {
        Predicate<Structure> isWreck = wreckPredicate(world);
        ChunkPos center = ChunkPos.containing(BlockPos.containing(pos));
        int chunkRadius = (int) (range / 16) + 1;
        StructureStart[] nearest = new StructureStart[1];
        double[] nearestDistSq = {Double.MAX_VALUE};
        forEachStructureStart(world, center, chunkRadius, isWreck, start -> {
            double distSq = distanceSq(wreckBox(start), pos);

            if (distSq <= range * range && distSq < nearestDistSq[0]) {
                nearestDistSq[0] = distSq;
                nearest[0] = start;
            }
        });
        return nearest[0];
    }

    public static boolean isContainerFull(ServerLevel world, BlockPos pos) {
        if (!isChunkLoadedAt(world, pos)) {
            return true;
        }

        BlockEntity blockEntity = world.getBlockEntity(pos);

        if (!(blockEntity instanceof RandomizableContainerBlockEntity container)) {
            return false;
        }

        LootableContainerAccessor accessor = (LootableContainerAccessor) container;

        if (accessor.ghostCrews$getLootTable() != null) {
            return true;
        }

        return !container.isEmpty();
    }

    public static void onCrewDeath(LivingEntity entity, DamageSource source) {
        if (!(entity.level() instanceof ServerLevel world)) {
            return;
        }

        if (!(entity instanceof Drowned drowned)) {
            return;
        }

        if (!(entity instanceof GhostCrewDrownedAccess access) || !access.ghostCrews$hasWreck()) {
            return;
        }

        Player killer = source.getEntity() instanceof Player player ? player : null;
        onCrewDeath(world, drowned, access.ghostCrews$getWreck(), access.ghostCrews$getCrewIndex(), killer);
    }

    public static void onCrewDeath(
            ServerLevel world,
            Drowned entity,
            long wreckKey,
            int crewIndex,
            @Nullable Player killer
    ) {
        WreckState state = WreckState.get(world);
        WreckRecord record = state.peek(wreckKey);

        if (record == null) {
            return;
        }

        CrewMember member = findMember(record, crewIndex);

        if (member == null) {
            return;
        }

        if (member.entityUuid == null || !member.entityUuid.equals(entity.getUUID())) {
            return;
        }

        member.entityUuid = null;
        member.lastDeathTick = world.getGameTime();
        state.setDirty();

        if (crewIndex != 0 || killer == null) {
            return;
        }

        WreckIdentity identity = identity(world, state, wreckKey, record);

        if (!record.logDropped) {
            record.logDropped = true;
            state.setDirty();
            entity.spawnAtLocation(world, WreckItems.logbook(identity));

            if (killer instanceof ServerPlayer serverKiller) {
                Advancements.grant(serverKiller, "captains_log");
            }
        }

        if (world.getRandom().nextFloat() < GhostCrewsConfig.get().hatChance) {
            entity.spawnAtLocation(world, WreckItems.captainsHat(identity));

            if (killer instanceof ServerPlayer serverKiller) {
                Advancements.grant(serverKiller, "dressed_for_the_sea");
            }
        }

        // A Lootr wreck never reports its chests empty, so the captain's death is its pacify trigger.
        if (record.hasLootr && !record.pacified) {
            StructureStart start = findWreckStart(world, wreckKey);

            if (start != null && isBoxLoaded(world, wreckBox(start))) {
                pacify(world, state, GhostCrewsConfig.get(), record, start, wreckKey);
            }
        }
    }

    public static void validateCrewMember(ServerLevel world, Entity entity, long wreckKey, int crewIndex) {
        WreckState state = WreckState.get(world);
        WreckRecord record = state.peek(wreckKey);
        CrewMember member = record == null ? null : findMember(record, crewIndex);
        boolean stray = record == null || record.pacified || member == null || member.entityUuid == null
                || !member.entityUuid.equals(entity.getUUID());

        if (stray) {
            entity.discard();
            return;
        }

        long chunkKey = entity.chunkPosition().pack();

        if (member.lastKnownChunk != chunkKey) {
            member.lastKnownChunk = chunkKey;
            state.setDirty();
        }

        // The goal selector is runtime state, not NBT, so a reloaded entity starts without the goal.
        if (entity instanceof GhostCrewDrownedAccess access) {
            access.ghostCrews$ensureWalkGoal();
        }

        // The tick count starts at 0 after a load, so the first check sets the home from the wreck box.
        if (entity instanceof Mob mob && (!mob.hasHome() || entity.tickCount <= 100)) {
            applyLeash(world, mob, wreckKey);
        }
    }

    /// Sets the leash target from the wreck's own box; does nothing while that box cannot be resolved yet.
    private static void applyLeash(ServerLevel world, Mob entity, long wreckKey) {
        StructureStart start = findWreckStart(world, wreckKey);

        if (start == null) {
            return;
        }

        BoundingBox box = wreckBox(start);
        entity.setHomeTo(box.getCenter(), homeRadius(box));
    }

    private static int homeRadius(BoundingBox box) {
        return Math.max(1, (int) Math.ceil(Math.hypot(box.getXSpan(), box.getZSpan()) / 2.0));
    }

    /// Returns the wreck's stored identity, or generates and stores one on first use.
    public static WreckIdentity identity(ServerLevel world, WreckState state, long key) {
        return identity(world, state, key, state.record(key));
    }

    /// A newly generated identity keeps an already-populated crew list at its own size.
    private static WreckIdentity identity(ServerLevel world, WreckState state, long key, WreckRecord record) {
        if (record.identity != null) {
            return record.identity;
        }

        WreckIdentity generated = WreckNaming.generate(world.getSeed(), key);
        record.identity = record.crew.isEmpty() ? generated : generated.withCrewSize(record.crew.size());
        state.setDirty();
        return record.identity;
    }

    private static void process(
            ServerLevel world,
            WreckState state,
            GhostCrewsConfig config,
            StructureStart start,
            long key
    ) {
        BoundingBox box = wreckBox(start);

        if (!isBoxLoaded(world, box)) {
            return;
        }

        WreckRecord record = state.record(key);

        if (!record.chestsScanned) {
            scanChests(world, box, record);
            record.chestsScanned = true;
            state.setDirty();
        }

        if (record.crew.isEmpty() && !record.pacified) {
            WreckIdentity identity = identity(world, state, key, record);
            for (int i = 0; i < identity.crewSize(); i++) {
                record.crew.add(new CrewMember(i));
            }
            state.setDirty();
        }

        if (record.pacified) {
            return;
        }

        if (!record.hasLootr && hasLootrContainer(world, record.chestPositions)) {
            record.hasLootr = true;
            state.setDirty();
        }

        if (!record.hasLootr && allEmpty(world, record.chestPositions)) {
            pacify(world, state, config, record, start, key);
            return;
        }

        WreckIdentity identity = identity(world, state, key, record);
        spawnCrew(world, state, config, record, box, key, identity, false);
    }

    /// Spawns crew slots that never had an entity yet, for a wreck beyond activation range.
    private static void spawnFirstCrew(
            ServerLevel world,
            WreckState state,
            GhostCrewsConfig config,
            StructureStart start,
            long key
    ) {
        BoundingBox box = wreckBox(start);

        if (!isBoxLoaded(world, box)) {
            return;
        }

        WreckRecord record = state.record(key);

        if (record.pacified) {
            return;
        }

        WreckIdentity identity = identity(world, state, key, record);

        if (record.crew.isEmpty()) {
            for (int i = 0; i < identity.crewSize(); i++) {
                record.crew.add(new CrewMember(i));
            }
            state.setDirty();
        }

        spawnCrew(world, state, config, record, box, key, identity, true);
    }

    private static void scanChests(ServerLevel world, BoundingBox box, WreckRecord record) {
        BlockPos.betweenClosedStream(box).forEach(pos -> {
            BlockEntity blockEntity = world.getBlockEntity(pos);

            if (blockEntity instanceof RandomizableContainerBlockEntity) {
                record.chestPositions.add(pos.asLong());
            }

            if (isLootrContainer(world, pos)) {
                record.hasLootr = true;
            }
        });
    }

    /// Lootr replaces a loot container with its own block, so its inventory never shows empty.
    private static boolean isLootrContainer(ServerLevel world, BlockPos pos) {
        Block block = world.getBlockState(pos).getBlock();
        Identifier id = world.registryAccess().lookupOrThrow(Registries.BLOCK).getKey(block);
        return "lootr".equals(id.getNamespace());
    }

    /// Catches a wreck scanned before Lootr converted its chests, on a later chunk load.
    private static boolean hasLootrContainer(ServerLevel world, List<Long> chestPositions) {
        for (long pos : chestPositions) {
            if (isLootrContainer(world, BlockPos.of(pos))) {
                return true;
            }
        }
        return false;
    }

    private static boolean allEmpty(ServerLevel world, List<Long> positions) {
        for (long pos : positions) {
            if (isContainerFull(world, BlockPos.of(pos))) {
                return false;
            }
        }
        return true;
    }

    private static void spawnCrew(
            ServerLevel world,
            WreckState state,
            GhostCrewsConfig config,
            WreckRecord record,
            BoundingBox box,
            long key,
            WreckIdentity identity,
            boolean firstSpawnOnly
    ) {
        List<BlockPos> candidates = null;
        for (CrewMember member : record.crew) {
            if (member.entityUuid != null) {
                if (world.getEntity(member.entityUuid) == null && world.areEntitiesLoaded(member.lastKnownChunk)) {
                    member.entityUuid = null;
                    member.lastDeathTick = world.getGameTime();
                    state.setDirty();
                }

                continue;
            }

            if (firstSpawnOnly) {
                if (member.lastDeathTick != CrewMember.NEVER_DIED) {
                    continue;
                }
            } else if (world.getGameTime() - member.lastDeathTick < config.respawnCooldownTicks) {
                continue;
            }

            if (candidates == null) {
                candidates = findSpawnCandidates(world, box);
            }

            if (candidates.isEmpty()) {
                continue;
            }

            BlockPos spawnPos = candidates.get(world.getRandom().nextInt(candidates.size()));
            Drowned drowned = EntityTypes.DROWNED.create(world, EntitySpawnReason.EVENT);

            if (drowned == null) {
                continue;
            }

            drowned.snapTo(
                    spawnPos.getX() + 0.5,
                    spawnPos.getY(),
                    spawnPos.getZ() + 0.5,
                    world.getRandom().nextFloat() * 360.0f,
                    0.0f
            );
            drowned.finalizeSpawn(
                    world,
                    world.getCurrentDifficultyAt(spawnPos),
                    EntitySpawnReason.EVENT,
                    new Zombie.ZombieGroupData(false, false)
            );
            drowned.setCanPickUpLoot(false);
            equip(drowned, member.index, identity);
            drowned.setPersistenceRequired();
            drowned.setHomeTo(box.getCenter(), homeRadius(box));
            ((GhostCrewDrownedAccess) drowned).ghostCrews$setWreck(key, member.index);
            world.addFreshEntity(drowned);
            member.entityUuid = drowned.getUUID();
            member.lastKnownChunk = ChunkPos.pack(spawnPos);
            state.setDirty();
        }
    }

    private static void equip(Drowned drowned, int index, WreckIdentity identity) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            drowned.setItemSlot(slot, ItemStack.EMPTY);
            drowned.setDropChance(slot, 0.0f);
        }

        if (index == 0) {
            drowned.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.TRIDENT));
            drowned.setItemSlot(EquipmentSlot.HEAD, WreckItems.captainCap());
            drowned.setCustomName(Component.translatableWithFallback(
                    "ghost_crews.crew.captain_name",
                    "Captain %s",
                    identity.captainSurname()
            ));
        } else if (index == 1) {
            drowned.setItemSlot(EquipmentSlot.HEAD, WreckItems.turtleHelmet());
            drowned.setCustomName(Component.translatableWithFallback(
                    "ghost_crews.crew.helmsman_name",
                    "Helmsman %s",
                    identity.crewName(index)
            ));
        } else {
            drowned.setItemSlot(EquipmentSlot.HEAD, WreckItems.sailorCap(identity.capColor()));
            drowned.setCustomName(Component.literal(identity.crewName(index)));
        }
    }

    /// Water spots inside the wreck box win over deck spots on top of the wreck.
    private static List<BlockPos> findSpawnCandidates(ServerLevel world, BoundingBox box) {
        List<BlockPos> water = new ArrayList<>();
        List<BlockPos> deck = new ArrayList<>();
        BlockPos.betweenClosedStream(box).forEach(pos -> {
            if (!isChunkLoadedAt(world, pos)) {
                return;
            }

            if (!isOpen(world, pos) || !isOpen(world, pos.above())) {
                return;
            }

            if (!world.getBlockState(pos.below()).isSolid()) {
                return;
            }

            if (isWater(world, pos)) {
                water.add(pos.immutable());
            } else {
                deck.add(pos.immutable());
            }
        });

        if (!water.isEmpty()) {
            return water;
        }

        if (deck.isEmpty()) {
            return deck;
        }

        int maxY = deck.stream().mapToInt(BlockPos::getY)
                .max()
                .orElseThrow();
        return deck.stream().filter(pos -> pos.getY() >= maxY - 2)
                .toList();
    }

    private static boolean isOpen(ServerLevel world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return state.isAir() || state.getFluidState().is(FluidTags.WATER);
    }

    private static boolean isWater(ServerLevel world, BlockPos pos) {
        return world.getFluidState(pos).is(FluidTags.WATER);
    }

    private static void pacify(
            ServerLevel world,
            WreckState state,
            GhostCrewsConfig config,
            WreckRecord record,
            StructureStart start,
            long key
    ) {
        record.pacified = true;
        for (CrewMember member : record.crew) {
            if (member.entityUuid == null) {
                continue;
            }

            Entity entity = world.getEntity(member.entityUuid);

            if (entity != null) {
                world.sendParticles(
                        ParticleTypes.SOUL,
                        entity.getX(),
                        entity.getY() + 1.0,
                        entity.getZ(),
                        12,
                        0.3,
                        0.5,
                        0.3,
                        0.02
                );
                world.playSound(
                        null,
                        entity.blockPosition(),
                        SoundEvents.DROWNED_DEATH,
                        SoundSource.HOSTILE,
                        1.0f,
                        0.5f
                );
                entity.discard();
            }

            member.entityUuid = null;
        }
        placeSign(world, wreckBox(start), identity(world, state, key, record).shipName());
        grantLaidToRest(world, config, wreckBox(start));
        state.setDirty();
    }

    private static void grantLaidToRest(ServerLevel world, GhostCrewsConfig config, BoundingBox box) {
        double rangeSq = (double) config.activationRange * config.activationRange;
        for (Player player : List.copyOf(world.players())) {
            if (player.isSpectator()) {
                continue;
            }

            if (distanceSq(box, player.position()) > rangeSq) {
                continue;
            }

            if (player instanceof ServerPlayer serverPlayer) {
                Advancements.grant(serverPlayer, "laid_to_rest");
            }
        }
    }

    private static void placeSign(ServerLevel world, BoundingBox box, String shipName) {
        List<BlockPos> candidates = findMastCandidates(world, box);
        for (BlockPos candidate : candidates) {
            if (trySign(world, candidate, shipName)) {
                return;
            }
        }
    }

    /// Splits the name at spaces into at most three lines that fit a sign. The fourth line holds "at rest".
    private static List<String> wrapForSign(String name) {
        List<String> lines = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String word : name.split(" ")) {
            if (current.length() > 0 && current.length() + 1 + word.length() > SIGN_LINE_CHARS && lines.size() < 2) {
                lines.add(current.toString());
                current.setLength(0);
            }

            if (current.length() > 0) {
                current.append(' ');
            }

            current.append(word);
        }
        lines.add(current.toString());
        return lines;
    }

    private static List<BlockPos> findMastCandidates(ServerLevel world, BoundingBox box) {
        List<BlockPos> candidates = new ArrayList<>();
        for (BlockPos pos : (Iterable<BlockPos>) BlockPos.betweenClosedStream(box)::iterator) {
            BlockState state = world.getBlockState(pos);

            if (state.is(BlockTags.LOGS) || state.is(BlockTags.PLANKS)) {
                candidates.add(pos.immutable());
            }
        }
        // The mast is built from logs, so any log beats a higher plank.
        candidates.sort(Comparator.<BlockPos>comparingInt(pos -> world.getBlockState(pos).is(BlockTags.LOGS) ? 0 : 1)
                .thenComparing(Comparator.<BlockPos>comparingInt(BlockPos::getY).reversed()));
        return candidates;
    }

    private static boolean trySign(ServerLevel world, BlockPos post, String shipName) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos target = post.relative(direction);

            if (!isChunkLoadedAt(world, target)) {
                continue;
            }

            BlockState targetState = world.getBlockState(target);
            boolean water = targetState.is(Blocks.WATER) && targetState.getFluidState().isSource();

            if (!targetState.isAir() && !water) {
                continue;
            }

            BlockState signState = Blocks.OAK_WALL_SIGN.defaultBlockState()
                    .setValue(WallSignBlock.FACING, direction)
                    .setValue(SignBlock.WATERLOGGED, water);
            world.setBlock(target, signState, Block.UPDATE_ALL);

            if (world.getBlockEntity(target) instanceof SignBlockEntity sign) {
                SignText.Mutable text = SignText.EMPTY.asMutable();
                List<String> nameLines = wrapForSign(shipName);
                for (int line = 0; line < nameLines.size(); line++) {
                    text.setLine(line, Component.literal(nameLines.get(line)));
                }
                text.setLine(nameLines.size(), Component.translatableWithFallback("ghost_crews.sign.at_rest", "at rest"));
                sign.setText(text.asImmutable(), SignTextSlot.FRONT);
                sign.setWaxed(true);
            }

            return true;
        }
        return false;
    }

    private static boolean isChunkLoadedAt(ServerLevel world, BlockPos pos) {
        return world.areEntitiesLoaded(ChunkPos.pack(
                SectionPos.blockToSectionCoord(pos.getX()),
                SectionPos.blockToSectionCoord(pos.getZ())
        ));
    }

    private static boolean isBoxLoaded(ServerLevel world, BoundingBox box) {
        int minChunkX = SectionPos.blockToSectionCoord(box.minX());
        int maxChunkX = SectionPos.blockToSectionCoord(box.maxX());
        int minChunkZ = SectionPos.blockToSectionCoord(box.minZ());
        int maxChunkZ = SectionPos.blockToSectionCoord(box.maxZ());
        for (int x = minChunkX; x <= maxChunkX; x++) {
            for (int z = minChunkZ; z <= maxChunkZ; z++) {
                if (!world.areEntitiesLoaded(ChunkPos.pack(x, z))) {
                    return false;
                }
            }
        }
        return true;
    }

    /// Reads structure references from already loaded chunks only, so no chunk is loaded or generated here.
    private static void forEachStructureStart(
            ServerLevel world,
            ChunkPos center,
            int chunkRadius,
            Predicate<Structure> filter,
            Consumer<StructureStart> consumer
    ) {
        for (int dx = -chunkRadius; dx <= chunkRadius; dx++) {
            for (int dz = -chunkRadius; dz <= chunkRadius; dz++) {
                int chunkX = center.x() + dx;
                int chunkZ = center.z() + dz;

                if (!world.areEntitiesLoaded(ChunkPos.pack(chunkX, chunkZ))) {
                    continue;
                }

                ChunkAccess chunk = world.getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);

                if (chunk == null) {
                    continue;
                }

                for (Map.Entry<Structure, LongSet> entry : chunk.getAllReferences().entrySet()) {
                    if (filter.test(entry.getKey())) {
                        resolveStarts(world, entry.getKey(), entry.getValue(), consumer);
                    }
                }
            }
        }
    }

    /// Resolves a start only from its own start chunk, and only if that chunk is already loaded.
    private static void resolveStarts(
            ServerLevel world,
            Structure structure,
            LongSet startChunkKeys,
            Consumer<StructureStart> consumer
    ) {
        for (long startChunkKey : startChunkKeys) {
            if (!world.areEntitiesLoaded(startChunkKey)) {
                continue;
            }

            ChunkPos startChunkPos = ChunkPos.unpack(startChunkKey);
            ChunkAccess startChunk = world.getChunk(startChunkPos.x(), startChunkPos.z(), ChunkStatus.FULL, false);

            if (startChunk == null) {
                continue;
            }

            StructureStart start = startChunk.getStartForStructure(structure);

            if (start != null && start.isValid()) {
                consumer.accept(start);
            }
        }
    }

    /// Resolves a wreck's own start chunk only, never a neighbour, and only if that chunk is loaded.
    @Nullable
    private static StructureStart findWreckStart(ServerLevel world, long key) {
        if (!world.areEntitiesLoaded(key)) {
            return null;
        }

        ChunkPos startPos = ChunkPos.unpack(key);
        ChunkAccess chunk = world.getChunk(startPos.x(), startPos.z(), ChunkStatus.FULL, false);

        if (chunk == null) {
            return null;
        }

        Predicate<Structure> isWreck = wreckPredicate(world);
        for (Structure structure : chunk.getAllReferences().keySet()) {
            if (!isWreck.test(structure)) {
                continue;
            }

            StructureStart start = chunk.getStartForStructure(structure);

            if (start != null && start.isValid() && start.getChunkPos().equals(startPos)) {
                return start;
            }
        }
        return null;
    }

    private static Predicate<Structure> wreckPredicate(ServerLevel world) {
        Registry<Structure> structures = world.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        return structure -> structures.wrapAsHolder(structure).is(WRECKS);
    }

    /// The start caches its box at the spawn height; the pieces carry the box after the wreck sinks to the floor.
    static BoundingBox wreckBox(StructureStart start) {
        return BoundingBox.encapsulatingBoxes(start.getPieces().stream()
                .map(StructurePiece::getBoundingBox)
                .toList())
                .orElseGet(start::getBoundingBox);
    }

    private static double distanceSq(BoundingBox box, Vec3 pos) {
        double x = Mth.clamp(pos.x, box.minX(), box.maxX());
        double y = Mth.clamp(pos.y, box.minY(), box.maxY());
        double z = Mth.clamp(pos.z, box.minZ(), box.maxZ());
        return pos.distanceToSqr(x, y, z);
    }

    @Nullable
    private static CrewMember findMember(WreckRecord record, int index) {
        for (CrewMember member : record.crew) {
            if (member.index == index) {
                return member;
            }
        }
        return null;
    }
}
