package com.lion.ghostcrews.wreck;

import com.lion.ghostcrews.GhostCrews;
import com.lion.ghostcrews.access.GhostCrewDrownedAccess;
import com.lion.ghostcrews.advancement.Advancements;
import com.lion.ghostcrews.config.GhostCrewsConfig;
import com.lion.ghostcrews.mixin.LootableContainerAccessor;
import net.minecraft.block.AbstractSignBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.WallSignBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.block.entity.SignText;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.DrownedEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructureStart;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.gen.structure.Structure;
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

public final class WreckManager {
    private static final TagKey<Structure> WRECKS = TagKey.of(
            RegistryKeys.STRUCTURE,
            new Identifier(GhostCrews.MOD_ID, "wrecks")
    );
    private static final int SIGN_LINE_CHARS = 15;
    private static final Map<ServerWorld, Long> LAST_TICK_TIMES = new WeakHashMap<>();

    private WreckManager() {}

    public static void tick(ServerWorld world) {
        long time = world.getTime();
        Long lastTime = LAST_TICK_TIMES.put(world, time);
        // Carpet /tick freeze holds world time still; skip the work rather than run it every tick.
        if (lastTime != null && lastTime == time) {
            return;
        }

        if (time % 100 != 0) {
            return;
        }

        List<? extends PlayerEntity> players = List.copyOf(world.getPlayers());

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

        for (PlayerEntity player : players) {
            if (player.isSpectator()) {
                continue;
            }

            ChunkPos center = player.getChunkPos();
            forEachStructureStart(world, center, chunkRadius, isWreck, start -> {
                long key = ChunkPos.toLong(start.getPos().x, start.getPos().z);

                if (processed.contains(key)) {
                    return;
                }

                double distSq = distanceSq(wreckBox(start), player.getPos());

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
    public static StructureStart findNearestWreck(ServerWorld world, Vec3d pos, double range) {
        Predicate<Structure> isWreck = wreckPredicate(world);
        ChunkPos center = new ChunkPos(BlockPos.ofFloored(pos));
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

    public static boolean isContainerFull(ServerWorld world, BlockPos pos) {
        if (!isChunkLoadedAt(world, pos)) {
            return true;
        }

        BlockEntity blockEntity = world.getBlockEntity(pos);

        if (!(blockEntity instanceof LootableContainerBlockEntity container)) {
            return false;
        }

        LootableContainerAccessor accessor = (LootableContainerAccessor) container;

        if (accessor.ghostCrews$getLootTableId() != null) {
            return true;
        }

        return accessor.ghostCrews$getInvStackList().stream()
                .anyMatch(stack -> !stack.isEmpty());
    }

    public static void onCrewDeath(LivingEntity entity, DamageSource source) {
        if (!(entity.getWorld() instanceof ServerWorld world)) {
            return;
        }

        if (!(entity instanceof DrownedEntity drowned)) {
            return;
        }

        if (!(entity instanceof GhostCrewDrownedAccess access) || !access.ghostCrews$hasWreck()) {
            return;
        }

        PlayerEntity killer = source.getAttacker() instanceof PlayerEntity player ? player : null;
        onCrewDeath(world, drowned, access.ghostCrews$getWreck(), access.ghostCrews$getCrewIndex(), killer);
    }

    public static void onCrewDeath(
            ServerWorld world,
            DrownedEntity entity,
            long wreckKey,
            int crewIndex,
            @Nullable PlayerEntity killer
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

        if (member.entityUuid == null || !member.entityUuid.equals(entity.getUuid())) {
            return;
        }

        member.entityUuid = null;
        member.lastDeathTick = world.getTime();
        state.markDirty();

        if (crewIndex != 0 || killer == null) {
            return;
        }

        WreckIdentity identity = identity(world, state, wreckKey, record);

        if (!record.logDropped) {
            record.logDropped = true;
            state.markDirty();
            entity.dropStack(WreckItems.logbook(identity));

            if (killer instanceof ServerPlayerEntity serverKiller) {
                Advancements.grant(serverKiller, "captains_log");
            }
        }

        if (world.getRandom().nextFloat() < GhostCrewsConfig.get().hatChance) {
            entity.dropStack(WreckItems.captainsHat(identity));

            if (killer instanceof ServerPlayerEntity serverKiller) {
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

    public static void validateCrewMember(ServerWorld world, Entity entity, long wreckKey, int crewIndex) {
        WreckState state = WreckState.get(world);
        WreckRecord record = state.peek(wreckKey);
        CrewMember member = record == null ? null : findMember(record, crewIndex);
        boolean stray = record == null || record.pacified || member == null || member.entityUuid == null
                || !member.entityUuid.equals(entity.getUuid());

        if (stray) {
            entity.discard();
            return;
        }

        long chunkKey = entity.getChunkPos().toLong();

        if (member.lastKnownChunk != chunkKey) {
            member.lastKnownChunk = chunkKey;
            state.markDirty();
        }

        // The goal selector is runtime state, not NBT, so a reloaded entity starts without the goal.
        if (entity instanceof GhostCrewDrownedAccess access) {
            access.ghostCrews$ensureWalkGoal();
        }

        // The age starts at 0 after a load, so the first check sets the home from the wreck box.
        if (entity instanceof MobEntity mob && (!mob.hasPositionTarget() || entity.age <= 100)) {
            applyLeash(world, mob, wreckKey);
        }
    }

    /// Sets the leash target from the wreck's own box; does nothing while that box cannot be resolved yet.
    private static void applyLeash(ServerWorld world, MobEntity entity, long wreckKey) {
        StructureStart start = findWreckStart(world, wreckKey);

        if (start == null) {
            return;
        }

        BlockBox box = wreckBox(start);
        entity.setPositionTarget(box.getCenter(), homeRadius(box));
    }

    private static int homeRadius(BlockBox box) {
        return Math.max(1, (int) Math.ceil(Math.hypot(box.getBlockCountX(), box.getBlockCountZ()) / 2.0));
    }

    /// Returns the wreck's stored identity, or generates and stores one on first use.
    public static WreckIdentity identity(ServerWorld world, WreckState state, long key) {
        return identity(world, state, key, state.record(key));
    }

    /// A newly generated identity keeps an already-populated crew list at its own size.
    private static WreckIdentity identity(ServerWorld world, WreckState state, long key, WreckRecord record) {
        if (record.identity != null) {
            return record.identity;
        }

        WreckIdentity generated = WreckNaming.generate(world.getSeed(), key);
        record.identity = record.crew.isEmpty() ? generated : generated.withCrewSize(record.crew.size());
        state.markDirty();
        return record.identity;
    }

    private static void process(
            ServerWorld world,
            WreckState state,
            GhostCrewsConfig config,
            StructureStart start,
            long key
    ) {
        BlockBox box = wreckBox(start);

        if (!isBoxLoaded(world, box)) {
            return;
        }

        WreckRecord record = state.record(key);

        if (!record.chestsScanned) {
            scanChests(world, box, record);
            record.chestsScanned = true;
            state.markDirty();
        }

        if (record.crew.isEmpty() && !record.pacified) {
            WreckIdentity identity = identity(world, state, key, record);
            for (int i = 0; i < identity.crewSize(); i++) {
                record.crew.add(new CrewMember(i));
            }
            state.markDirty();
        }

        if (record.pacified) {
            return;
        }

        if (!record.hasLootr && hasLootrContainer(world, record.chestPositions)) {
            record.hasLootr = true;
            state.markDirty();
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
            ServerWorld world,
            WreckState state,
            GhostCrewsConfig config,
            StructureStart start,
            long key
    ) {
        BlockBox box = wreckBox(start);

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
            state.markDirty();
        }

        spawnCrew(world, state, config, record, box, key, identity, true);
    }

    private static void scanChests(ServerWorld world, BlockBox box, WreckRecord record) {
        BlockPos.stream(box).forEach(pos -> {
            BlockEntity blockEntity = world.getBlockEntity(pos);

            if (blockEntity instanceof LootableContainerBlockEntity) {
                record.chestPositions.add(pos.asLong());
            }

            if (isLootrContainer(world, pos)) {
                record.hasLootr = true;
            }
        });
    }

    /// Lootr replaces a loot container with its own block, so its inventory never shows empty.
    private static boolean isLootrContainer(ServerWorld world, BlockPos pos) {
        Block block = world.getBlockState(pos).getBlock();
        Identifier id = world.getRegistryManager().get(RegistryKeys.BLOCK).getId(block);
        return "lootr".equals(id.getNamespace());
    }

    /// Catches a wreck scanned before Lootr converted its chests, on a later chunk load.
    private static boolean hasLootrContainer(ServerWorld world, List<Long> chestPositions) {
        for (long pos : chestPositions) {
            if (isLootrContainer(world, BlockPos.fromLong(pos))) {
                return true;
            }
        }
        return false;
    }

    private static boolean allEmpty(ServerWorld world, List<Long> positions) {
        for (long pos : positions) {
            if (isContainerFull(world, BlockPos.fromLong(pos))) {
                return false;
            }
        }
        return true;
    }

    private static void spawnCrew(
            ServerWorld world,
            WreckState state,
            GhostCrewsConfig config,
            WreckRecord record,
            BlockBox box,
            long key,
            WreckIdentity identity,
            boolean firstSpawnOnly
    ) {
        List<BlockPos> candidates = null;
        for (CrewMember member : record.crew) {
            if (member.entityUuid != null) {
                if (world.getEntity(member.entityUuid) == null && world.isChunkLoaded(member.lastKnownChunk)) {
                    member.entityUuid = null;
                    member.lastDeathTick = world.getTime();
                    state.markDirty();
                }

                continue;
            }

            if (firstSpawnOnly) {
                if (member.lastDeathTick != CrewMember.NEVER_DIED) {
                    continue;
                }
            } else if (world.getTime() - member.lastDeathTick < config.respawnCooldownTicks) {
                continue;
            }

            if (candidates == null) {
                candidates = findSpawnCandidates(world, box);
            }

            if (candidates.isEmpty()) {
                continue;
            }

            BlockPos spawnPos = candidates.get(world.getRandom().nextInt(candidates.size()));
            DrownedEntity drowned = EntityType.DROWNED.create(world);

            if (drowned == null) {
                continue;
            }

            drowned.refreshPositionAndAngles(
                    spawnPos.getX() + 0.5,
                    spawnPos.getY(),
                    spawnPos.getZ() + 0.5,
                    world.getRandom().nextFloat() * 360.0f,
                    0.0f
            );
            drowned.initialize(
                    world,
                    world.getLocalDifficulty(spawnPos),
                    SpawnReason.EVENT,
                    new ZombieEntity.ZombieData(false, false),
                    null
            );
            drowned.setCanPickUpLoot(false);
            equip(drowned, member.index, identity);
            drowned.setPersistent();
            drowned.setPositionTarget(box.getCenter(), homeRadius(box));
            ((GhostCrewDrownedAccess) drowned).ghostCrews$setWreck(key, member.index);
            world.spawnEntity(drowned);
            member.entityUuid = drowned.getUuid();
            member.lastKnownChunk = ChunkPos.toLong(spawnPos);
            state.markDirty();
        }
    }

    private static void equip(DrownedEntity drowned, int index, WreckIdentity identity) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            drowned.equipStack(slot, ItemStack.EMPTY);
            drowned.setEquipmentDropChance(slot, 0.0f);
        }

        if (index == 0) {
            drowned.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.TRIDENT));
            drowned.equipStack(EquipmentSlot.HEAD, WreckItems.captainCap());
            drowned.setCustomName(Text.translatableWithFallback(
                    "ghost_crews.crew.captain_name",
                    "Captain %s",
                    identity.captainSurname()
            ));
        } else if (index == 1) {
            drowned.equipStack(EquipmentSlot.HEAD, WreckItems.turtleHelmet());
            drowned.setCustomName(Text.translatableWithFallback(
                    "ghost_crews.crew.helmsman_name",
                    "Helmsman %s",
                    identity.crewName(index)
            ));
        } else {
            drowned.equipStack(EquipmentSlot.HEAD, WreckItems.sailorCap(identity.capColor()));
            drowned.setCustomName(Text.literal(identity.crewName(index)));
        }
    }

    /// Water spots inside the wreck box win over deck spots on top of the wreck.
    private static List<BlockPos> findSpawnCandidates(ServerWorld world, BlockBox box) {
        List<BlockPos> water = new ArrayList<>();
        List<BlockPos> deck = new ArrayList<>();
        BlockPos.stream(box).forEach(pos -> {
            if (!isChunkLoadedAt(world, pos)) {
                return;
            }

            if (!isOpen(world, pos) || !isOpen(world, pos.up())) {
                return;
            }

            if (!world.getBlockState(pos.down()).isSolid()) {
                return;
            }

            if (isWater(world, pos)) {
                water.add(pos.toImmutable());
            } else {
                deck.add(pos.toImmutable());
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

    private static boolean isOpen(ServerWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return state.isAir() || state.getFluidState().isIn(FluidTags.WATER);
    }

    private static boolean isWater(ServerWorld world, BlockPos pos) {
        return world.getFluidState(pos).isIn(FluidTags.WATER);
    }

    private static void pacify(
            ServerWorld world,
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
                world.spawnParticles(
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
                        entity.getBlockPos(),
                        SoundEvents.ENTITY_DROWNED_DEATH,
                        SoundCategory.HOSTILE,
                        1.0f,
                        0.5f
                );
                entity.discard();
            }

            member.entityUuid = null;
        }
        placeSign(world, wreckBox(start), identity(world, state, key, record).shipName());
        grantLaidToRest(world, config, wreckBox(start));
        state.markDirty();
    }

    private static void grantLaidToRest(ServerWorld world, GhostCrewsConfig config, BlockBox box) {
        double rangeSq = (double) config.activationRange * config.activationRange;
        for (PlayerEntity player : List.copyOf(world.getPlayers())) {
            if (player.isSpectator()) {
                continue;
            }

            if (distanceSq(box, player.getPos()) > rangeSq) {
                continue;
            }

            if (player instanceof ServerPlayerEntity serverPlayer) {
                Advancements.grant(serverPlayer, "laid_to_rest");
            }
        }
    }

    private static void placeSign(ServerWorld world, BlockBox box, String shipName) {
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

    private static List<BlockPos> findMastCandidates(ServerWorld world, BlockBox box) {
        List<BlockPos> candidates = new ArrayList<>();
        for (BlockPos pos : (Iterable<BlockPos>) BlockPos.stream(box)::iterator) {
            BlockState state = world.getBlockState(pos);

            if (state.isIn(BlockTags.LOGS) || state.isIn(BlockTags.PLANKS)) {
                candidates.add(pos.toImmutable());
            }
        }
        // The mast is built from logs, so any log beats a higher plank.
        candidates.sort(Comparator.<BlockPos>comparingInt(
                pos -> world.getBlockState(pos).isIn(BlockTags.LOGS) ? 0 : 1
        )
                .thenComparing(Comparator.comparingInt(BlockPos::getY).reversed()));
        return candidates;
    }

    private static boolean trySign(ServerWorld world, BlockPos post, String shipName) {
        for (Direction direction : Direction.Type.HORIZONTAL) {
            BlockPos target = post.offset(direction);

            if (!isChunkLoadedAt(world, target)) {
                continue;
            }

            BlockState targetState = world.getBlockState(target);
            boolean water = targetState.isOf(Blocks.WATER) && targetState.getFluidState().isStill();

            if (!targetState.isAir() && !water) {
                continue;
            }

            BlockState signState = Blocks.OAK_WALL_SIGN.getDefaultState()
                    .with(WallSignBlock.FACING, direction)
                    .with(AbstractSignBlock.WATERLOGGED, water);
            world.setBlockState(target, signState, Block.NOTIFY_ALL);

            if (world.getBlockEntity(target) instanceof SignBlockEntity sign) {
                SignText text = new SignText();
                List<String> nameLines = wrapForSign(shipName);
                for (int line = 0; line < nameLines.size(); line++) {
                    text = text.withMessage(line, Text.literal(nameLines.get(line)));
                }
                text = text.withMessage(nameLines.size(), Text.translatableWithFallback("ghost_crews.sign.at_rest", "at rest"));
                sign.setText(text, true);
                sign.setWaxed(true);
            }

            return true;
        }
        return false;
    }

    private static boolean isChunkLoadedAt(ServerWorld world, BlockPos pos) {
        return world.isChunkLoaded(ChunkPos.toLong(
                ChunkSectionPos.getSectionCoord(pos.getX()),
                ChunkSectionPos.getSectionCoord(pos.getZ())
        ));
    }

    private static boolean isBoxLoaded(ServerWorld world, BlockBox box) {
        int minChunkX = ChunkSectionPos.getSectionCoord(box.getMinX());
        int maxChunkX = ChunkSectionPos.getSectionCoord(box.getMaxX());
        int minChunkZ = ChunkSectionPos.getSectionCoord(box.getMinZ());
        int maxChunkZ = ChunkSectionPos.getSectionCoord(box.getMaxZ());
        for (int x = minChunkX; x <= maxChunkX; x++) {
            for (int z = minChunkZ; z <= maxChunkZ; z++) {
                if (!world.isChunkLoaded(ChunkPos.toLong(x, z))) {
                    return false;
                }
            }
        }
        return true;
    }

    /// Reads structure references from already loaded chunks only, so no chunk is loaded or generated here.
    private static void forEachStructureStart(
            ServerWorld world,
            ChunkPos center,
            int chunkRadius,
            Predicate<Structure> filter,
            Consumer<StructureStart> consumer
    ) {
        for (int dx = -chunkRadius; dx <= chunkRadius; dx++) {
            for (int dz = -chunkRadius; dz <= chunkRadius; dz++) {
                int chunkX = center.x + dx;
                int chunkZ = center.z + dz;

                if (!world.isChunkLoaded(ChunkPos.toLong(chunkX, chunkZ))) {
                    continue;
                }

                Chunk chunk = world.getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);

                if (chunk == null) {
                    continue;
                }

                for (Map.Entry<Structure, LongSet> entry : chunk.getStructureReferences().entrySet()) {
                    if (filter.test(entry.getKey())) {
                        resolveStarts(world, entry.getKey(), entry.getValue(), consumer);
                    }
                }
            }
        }
    }

    /// Resolves a start only from its own start chunk, and only if that chunk is already loaded.
    private static void resolveStarts(
            ServerWorld world,
            Structure structure,
            LongSet startChunkKeys,
            Consumer<StructureStart> consumer
    ) {
        for (long startChunkKey : startChunkKeys) {
            if (!world.isChunkLoaded(startChunkKey)) {
                continue;
            }

            ChunkPos startChunkPos = new ChunkPos(startChunkKey);
            Chunk startChunk = world.getChunk(startChunkPos.x, startChunkPos.z, ChunkStatus.FULL, false);

            if (startChunk == null) {
                continue;
            }

            StructureStart start = startChunk.getStructureStart(structure);

            if (start != null && start.hasChildren()) {
                consumer.accept(start);
            }
        }
    }

    /// Resolves a wreck's own start chunk only, never a neighbour, and only if that chunk is loaded.
    @Nullable
    private static StructureStart findWreckStart(ServerWorld world, long key) {
        if (!world.isChunkLoaded(key)) {
            return null;
        }

        ChunkPos startPos = new ChunkPos(key);
        Chunk chunk = world.getChunk(startPos.x, startPos.z, ChunkStatus.FULL, false);

        if (chunk == null) {
            return null;
        }

        Predicate<Structure> isWreck = wreckPredicate(world);
        for (Structure structure : chunk.getStructureReferences().keySet()) {
            if (!isWreck.test(structure)) {
                continue;
            }

            StructureStart start = chunk.getStructureStart(structure);

            if (start != null && start.hasChildren() && start.getPos().equals(startPos)) {
                return start;
            }
        }
        return null;
    }

    private static Predicate<Structure> wreckPredicate(ServerWorld world) {
        Registry<Structure> structures = world.getRegistryManager().get(RegistryKeys.STRUCTURE);
        return structure -> structures.getEntry(structure).isIn(WRECKS);
    }

    /// The start caches its box at the spawn height; the pieces carry the box after the wreck sinks to the floor.
    static BlockBox wreckBox(StructureStart start) {
        return BlockBox.encompass(start.getChildren().stream()
                .map(StructurePiece::getBoundingBox)
                .toList())
                .orElseGet(start::getBoundingBox);
    }

    private static double distanceSq(BlockBox box, Vec3d pos) {
        double x = MathHelper.clamp(pos.x, box.getMinX(), box.getMaxX());
        double y = MathHelper.clamp(pos.y, box.getMinY(), box.getMaxY());
        double z = MathHelper.clamp(pos.z, box.getMinZ(), box.getMaxZ());
        return pos.squaredDistanceTo(x, y, z);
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
