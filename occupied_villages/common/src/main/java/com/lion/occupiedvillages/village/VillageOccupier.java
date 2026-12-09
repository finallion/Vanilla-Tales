package com.lion.occupiedvillages.village;

import com.lion.occupiedvillages.access.CaptiveMark;
import com.lion.occupiedvillages.access.GarrisonMark;
import com.lion.occupiedvillages.config.OccupiedVillagesConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import it.unimi.dsi.fastutil.longs.LongSet;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class VillageOccupier {
    private VillageOccupier() {}

    private static final Map<EntityType<?>, Boolean> RAIDER_TYPE_CACHE = new HashMap<>();
    private static final int VILLAGE_SPAWN_ATTEMPTS = 20;
    private static final List<MemoryModuleType<GlobalPos>> VILLAGE_MEMORIES = List.of(
            MemoryModuleType.HOME,
            MemoryModuleType.JOB_SITE,
            MemoryModuleType.MEETING_POINT
    );
    private static final int SPAWN_BELOW_ANCHOR = 3;
    private static final int SPAWN_ABOVE_ANCHOR = 2;
    private static final int GROUND_SEARCH_DEPTH = 16;

    public static boolean occupy(
            ServerLevel world,
            VillageState state,
            long key,
            StructureStart start,
            OccupiedVillagesConfig config
    ) {
        if (state.isKnown(key)) {
            return false;
        }

        BoundingBox box = villageBox(start);
        BlockPos bellPos = findBell(world, box);

        if (bellPos == null) {
            return false;
        }

        if (!VillageState.areaLoaded(world, bellPos, 32)) {
            return false;
        }

        VillageRecord record = new VillageRecord();
        record.bellPos = bellPos;

        removeGolems(world, box);
        lootChests(world, start.getPieces(), record);
        spawnGarrison(world, record, key, box, villagePieceBoxes(start, box), config);

        state.put(key, record);
        markNewCaptives(world, record, key, start);
        return true;
    }

    private static void markCaptive(Mob captive, long key, VillageRecord record) {
        ((CaptiveMark) captive).occupiedVillages$setCaptiveVillage(key);
        record.captives.add(captive.getUUID());

        if (captive instanceof Villager) {
            CaptiveHold.hold(captive);
            record.unplaced.add(captive.getUUID());
        } else {
            captive.setNoAi(true);
        }
    }

    /// Removes a stale garrison member or an unnamed golem that loads in an occupied village.
    public static void onEntityLoad(ServerLevel world, Entity entity) {
        if (entity instanceof GarrisonMark garrison && garrison.occupiedVillages$isGarrison()) {
            VillageRecord record = VillageState.get(world).get(garrison.occupiedVillages$getGarrisonVillage());
            // A garrison member that was unloaded during a liberation leaves as soon as it loads.
            if (record == null || record.status == VillageStatus.LIBERATED) {
                world.getServer().execute(entity::discard);
            }

            return;
        }

        if (entity instanceof IronGolem golem && !golem.isPlayerCreated() && !golem.hasCustomName()
                && VillageState.get(world).occupiedKeyAt(golem.blockPosition()) != null) {
            world.getServer().execute(golem::discard);
        }
    }

    public static boolean tickCaptives(ServerLevel world, VillageRecord record) {
        boolean changed = false;
        for (UUID uuid : record.captives) {
            if (holdCaptive(world, record, uuid)) {
                changed = true;
            }
        }
        return changed;
    }

    private static void markNewCaptives(ServerLevel world, VillageRecord record, long key, StructureStart start) {
        List<? extends Mob> found = world.getEntities(
                EntityTypeTest.forClass(Mob.class),
                entity -> BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(entity.getType()).is(GarrisonTags.CAPTIVES)
                && !((CaptiveMark) entity).occupiedVillages$isCaptive()
                && belongsToVillage(world, record, start, entity)
        );
        for (Mob captive : found) {
            markCaptive(captive, key, record);
        }
    }

    /// A mob belongs where its village memories point, else where it stands.
    private static boolean belongsToVillage(
            ServerLevel world,
            VillageRecord record,
            StructureStart start,
            Mob mob
    ) {
        Brain<?> brain = mob.getBrain();
        boolean hasPointer = false;
        for (MemoryModuleType<GlobalPos> type : VILLAGE_MEMORIES) {
            if (!brain.hasMemoryValue(type)) {
                continue;
            }

            Optional<GlobalPos> pointer = brain.getMemoryInternal(type);

            if (pointer == null || pointer.isEmpty()) {
                continue;
            }

            hasPointer = true;

            if (pointsIntoVillage(world, record, start, pointer.get())) {
                return true;
            }
        }
        return !hasPointer && record.contains(mob.blockPosition());
    }

    private static boolean pointsIntoVillage(
            ServerLevel world,
            VillageRecord record,
            StructureStart start,
            GlobalPos pointer
    ) {
        if (pointer.dimension() != world.dimension()) {
            return false;
        }

        return pointer.pos().equals(record.bellPos) || world.structureManager().structureHasPieceAt(pointer.pos(), start);
    }

    private static boolean holdCaptive(ServerLevel world, VillageRecord record, UUID uuid) {
        Entity entity = world.getEntity(uuid);

        if (!(entity instanceof Mob captive) || !captive.isAlive()) {
            return false;
        }

        CaptiveHold.hold(captive);
        // A captive villager keeps its AI; only its walking speed is zero.
        if (captive instanceof Villager && captive.isNoAi()) {
            captive.setNoAi(false);
        }

        boolean changed = record.unplaced.contains(uuid) && placeInHouse(world, record, captive);
        BlockPos bed = ownBedPos(world, captive);

        if (bed != null && record.contains(bed) && barNearestDoorNearBed(world, record, bed)) {
            changed = true;
        }

        return changed;
    }

    /// Moves a new captive next to its bed and bars the nearest door in the same step. Retries until both are ready.
    private static boolean placeInHouse(ServerLevel world, VillageRecord record, Mob captive) {
        BlockPos bed = ownBedPos(world, captive);

        if (bed == null || !record.contains(bed)) {
            BlockPos villageCenter = new BlockPos(
                    (record.perimeterMin.getX() + record.perimeterMax.getX()) / 2,
                    captive.getBlockY(),
                    (record.perimeterMin.getZ() + record.perimeterMax.getZ()) / 2
            );
            int radius = Math.max(
                    record.perimeterMax.getX() - villageCenter.getX(),
                    record.perimeterMax.getZ() - villageCenter.getZ()
            );

            if (!VillageState.areaLoaded(world, villageCenter, radius)) {
                return false;
            }

            BlockPos from = captive.blockPosition();
            bed = world.getPoiManager()
                .getInSquare(entry -> entry.is(PoiTypes.HOME), villageCenter, radius, PoiManager.Occupancy.ANY)
                .map(PoiRecord::getPos)
                .filter(record::contains)
                .min(Comparator.comparingDouble(pos -> pos.distSqr(from)))
                .orElse(null);
        }

        if (bed == null) {
            record.unplaced.remove(captive.getUUID());
            return true;
        }

        if (!VillageState.areaLoaded(world, bed, 1)) {
            return false;
        }

        if (!doorLookupReady(world, bed)) {
            return false;
        }

        BlockPos spot = bed;
        for (BlockPos candidate : new BlockPos[]{bed.north(), bed.south(), bed.east(), bed.west()}) {
            if (world.getBlockState(candidate).isAir() && world.getBlockState(candidate.above()).isAir()
                && world.getBlockState(candidate.below()).isRedstoneConductor(world, candidate.below())) {
                spot = candidate;
                break;
            }
        }

        if (captive.isPassenger()) {
            captive.stopRiding();
        }

        if (captive.isSleeping()) {
            captive.stopSleeping();
        }

        captive.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, captive.getYRot(), captive.getXRot());
        captive.getNavigation().stop();
        captive.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        captive.getBrain().eraseMemory(MemoryModuleType.PATH);
        barNearestDoorNearBed(world, record, bed);
        record.unplaced.remove(captive.getUUID());
        return true;
    }

    @Nullable
    private static BlockPos ownBedPos(ServerLevel world, Mob captive) {
        // A mob with a goal AI, such as a modded guard, has no HOME memory at all.
        if (!captive.getBrain().hasMemoryValue(MemoryModuleType.HOME)) {
            return null;
        }

        Optional<GlobalPos> home = captive.getBrain().getMemoryInternal(MemoryModuleType.HOME);

        if (home == null || home.isEmpty() || home.get().dimension() != world.dimension()) {
            return null;
        }

        return home.get().pos();
    }

    private static boolean barNearestDoorNearBed(ServerLevel world, VillageRecord record, BlockPos bed) {
        long bedKey = bed.asLong();

        if (record.barredBeds.contains(bedKey)) {
            return false;
        }

        if (!doorLookupReady(world, bed)) {
            return false;
        }

        BoundingBox housePiece = pieceBoxContaining(world, bed);
        record.barredBeds.add(bedKey);

        if (housePiece != null) {
            BlockPos nearestDoor = nearestDoorInBox(world, housePiece, bed);

            if (nearestDoor != null) {
                barDoor(world, nearestDoor, record);
            }
        }

        return true;
    }

    /// A bed outside every village piece has no door to bar.
    private static boolean doorLookupReady(ServerLevel world, BlockPos bed) {
        if (!villageStartsLoaded(world, bed)) {
            return false;
        }

        BoundingBox housePiece = pieceBoxContaining(world, bed);
        return housePiece == null || VillageState.boxLoaded(world, housePiece);
    }

    @Nullable
    private static BlockPos nearestDoorInBox(ServerLevel world, BoundingBox box, BlockPos from) {
        BlockPos nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(
                new BlockPos(box.minX(), box.minY(), box.minZ()),
                new BlockPos(box.maxX(), box.maxY(), box.maxZ())
        )) {
            BlockState state = world.getBlockState(pos);

            if (!state.is(BlockTags.WOODEN_DOORS) || !state.hasProperty(DoorBlock.HALF)
                || state.getValue(DoorBlock.HALF) != DoubleBlockHalf.LOWER) {
                continue;
            }

            double distance = pos.distSqr(from);

            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = pos.immutable();
            }
        }
        return nearest;
    }

    private static boolean villageStartsLoaded(ServerLevel world, BlockPos pos) {
        if (world.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) {
            return false;
        }

        Registry<Structure> structures = world.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        Map<Structure, LongSet> references = world.structureManager().getAllStructuresAt(pos);
        for (Map.Entry<Structure, LongSet> entry : references.entrySet()) {
            if (!structures.wrapAsHolder(entry.getKey()).is(StructureTags.VILLAGE)) {
                continue;
            }

            for (long startChunk : entry.getValue()) {
                if (world.getChunkSource().getChunkNow(ChunkPos.getX(startChunk), ChunkPos.getZ(startChunk)) == null) {
                    return false;
                }
            }
        }
        return true;
    }

    @Nullable
    private static BoundingBox pieceBoxContaining(ServerLevel world, BlockPos pos) {
        Registry<Structure> structures = world.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        for (StructureStart start : world.structureManager().startsForStructure(
                SectionPos.blockToSectionCoord(pos.getX()),
                SectionPos.blockToSectionCoord(pos.getZ()),
                structure -> structures.wrapAsHolder(structure).is(StructureTags.VILLAGE)
        )) {
            for (StructurePiece piece : start.getPieces()) {
                if (piece instanceof PoolElementStructurePiece && piece.getBoundingBox().isInside(pos)) {
                    return piece.getBoundingBox();
                }
            }
        }
        return null;
    }

    private static void barDoor(ServerLevel world, BlockPos pos, VillageRecord record) {
        BlockPos otherWing = otherDoorWing(world, pos);
        replaceDoorWithBars(world, pos, record);

        if (otherWing != null) {
            replaceDoorWithBars(world, otherWing, record);
        }
    }

    /// The other wing has the same facing and the opposite hinge, on the side away from the hinge.
    @Nullable
    private static BlockPos otherDoorWing(ServerLevel world, BlockPos pos) {
        BlockState door = world.getBlockState(pos);

        if (!(door.getBlock() instanceof DoorBlock)) {
            return null;
        }

        Direction facing = door.getValue(DoorBlock.FACING);
        DoorHingeSide hinge = door.getValue(DoorBlock.HINGE);
        BlockPos neighbor = pos.relative(hinge == DoorHingeSide.RIGHT ? facing.getCounterClockWise() : facing.getClockWise());

        if (world.getChunkSource().getChunkNow(neighbor.getX() >> 4, neighbor.getZ() >> 4) == null) {
            return null;
        }

        BlockState other = world.getBlockState(neighbor);
        boolean isOtherWing = other.getBlock() instanceof DoorBlock && other.is(BlockTags.WOODEN_DOORS)
            && other.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER
            && other.getValue(DoorBlock.FACING) == facing
            && other.getValue(DoorBlock.HINGE) != hinge;
        return isOtherWing ? neighbor : null;
    }

    private static void replaceDoorWithBars(ServerLevel world, BlockPos pos, VillageRecord record) {
        BlockState state = world.getBlockState(pos);
        BlockPos upperPos = pos.above();
        BlockState upperState = world.getBlockState(upperPos);
        record.replacedDoors.add(new VillageRecord.DoorRecord(pos.asLong(), state, upperState));

        world.setBlock(pos, Blocks.IRON_BARS.defaultBlockState(), Block.UPDATE_ALL);
        world.setBlock(upperPos, Blocks.IRON_BARS.defaultBlockState(), Block.UPDATE_ALL);
        world.setBlock(pos, Block.updateFromNeighbourShapes(world.getBlockState(pos), world, pos), Block.UPDATE_ALL);
        world.setBlock(upperPos, Block.updateFromNeighbourShapes(world.getBlockState(upperPos), world, upperPos), Block.UPDATE_ALL);
    }

    public static int reinforce(ServerLevel world, VillageRecord record, long key, OccupiedVillagesConfig config) {
        int amount = (int) Math.ceil(record.initialGarrison / 2.0);
        List<EntityType<?>> pool = garrisonPool(world);
        RandomSource random = world.getRandom();
        List<BoundingBox> areas = villagePieceBoxes(findVillageStart(world, record.bellPos), perimeterBox(record));
        int spawned = 0;

        for (int i = 0; i < amount; i++) {
            BlockPos pos = randomVillageSurfacePos(world, areas, record.bellPos, random);

            if (pos == null) {
                continue;
            }

            if (spawnGarrisonMember(
                    world,
                    pool.get(random.nextInt(pool.size())),
                    pos,
                    key,
                    GarrisonRole.GUARD,
                    record.perimeterMin,
                    record.perimeterMax,
                    record
            )) {
                spawned++;
            }
        }

        if (spawned > 0) {
            record.totalGarrisonSpawned += spawned;
            playRaidHorn(world, record.bellPos, config.activationRange);
        }

        return spawned;
    }

    /// Flags garrison members missing right when Peaceful ends.
    public static void markMissingAsPending(ServerLevel world, VillageRecord record) {
        for (VillageRecord.GarrisonMember member : record.garrison) {
            if (!member.pending && world.getEntity(member.uuid) == null) {
                member.pending = true;
            }
        }
    }

    /// Resolves pending members once their last-known neighbourhood loads, never forcing a chunk load itself.
    public static boolean resolvePendingGarrison(ServerLevel world, VillageRecord record, long key) {
        RandomSource random = world.getRandom();
        List<EntityType<?>> pool = null;
        boolean changed = false;

        for (VillageRecord.GarrisonMember member : record.garrison) {
            if (!member.pending) {
                continue;
            }

            if (!VillageState.neighborhoodLoaded(world, member.lastPos)) {
                continue;
            }

            if (world.getEntity(member.uuid) != null) {
                member.pending = false;
                changed = true;
                continue;
            }

            if (member.role == GarrisonRole.LEADER) {
                Raider leader = trySpawnLeader(world, member.post);

                if (leader == null) {
                    continue;
                }

                ((GarrisonMark) leader).occupiedVillages$setGarrison(key, member.post, GarrisonRole.LEADER, record.perimeterMin, record.perimeterMax);
                member.uuid = leader.getUUID();
                member.lastPos = leader.blockPosition();
                member.pending = false;
                changed = true;
                continue;
            }

            if (pool == null) {
                pool = garrisonPool(world);
            }

            BlockPos pos = randomSurfacePos(world, member.post, 8, random, false);

            if (pos == null) {
                continue;
            }

            EntityType<?> type = pool.get(random.nextInt(pool.size()));
            Entity spawned = type.spawn(world, pos, EntitySpawnReason.EVENT);

            if (!(spawned instanceof Raider raider)) {
                continue;
            }

            raider.setPersistenceRequired();
            raider.setCanJoinRaid(false);
            ((GarrisonMark) raider).occupiedVillages$setGarrison(key, member.post, member.role, record.perimeterMin, record.perimeterMax);
            member.uuid = raider.getUUID();
            member.lastPos = raider.blockPosition();
            member.pending = false;

            if (type == EntityTypes.EVOKER) {
                record.hadEvoker = true;
            }

            changed = true;
        }
        return changed;
    }

    /// Plays close to each listener, like the vanilla raid horn, so distance attenuation never mutes it.
    public static void playRaidHorn(ServerLevel world, BlockPos pos, double range) {
        Vec3 source = Vec3.atCenterOf(pos);
        long seed = world.getRandom().nextLong();
        for (ServerPlayer player : world.players()) {
            Vec3 playerPos = player.position();
            double dx = source.x - playerPos.x;
            double dz = source.z - playerPos.z;
            double distance = Math.sqrt(dx * dx + dz * dz);

            if (distance > range) {
                continue;
            }

            double soundX = distance > 1.0E-4 ? playerPos.x + 13.0 / distance * dx : playerPos.x;
            double soundZ = distance > 1.0E-4 ? playerPos.z + 13.0 / distance * dz : playerPos.z;
            ((ServerCommonPacketListenerImpl) player.connection).send(
                    new ClientboundSoundPacket(
                            SoundEvents.RAID_HORN,
                            SoundSource.NEUTRAL,
                            soundX,
                            playerPos.y,
                            soundZ,
                            64.0f,
                            1.0f,
                            seed
                    ),
                    null
            );
        }
    }

    /// Only vanilla village pieces count, so an appended mineshaft never grows the box underground.
    private static BoundingBox villageBox(StructureStart start) {
        List<BoundingBox> pieceBoxes = new ArrayList<>();
        for (StructurePiece piece : start.getPieces()) {
            if (piece instanceof PoolElementStructurePiece) {
                pieceBoxes.add(piece.getBoundingBox());
            }
        }
        return BoundingBox.encapsulatingBoxes(pieceBoxes).orElseGet(start::getBoundingBox);
    }

    /// Null means the POI ring is not loaded yet; a village without a bell uses its centre.
    @Nullable
    private static BlockPos findBell(ServerLevel world, BoundingBox box) {
        BlockPos center = box.getCenter();
        int radius = Math.max(box.maxX() - box.minX(), box.maxZ() - box.minZ()) / 2 + 8;

        if (!chunksLoaded(world, center, radius)) {
            return null;
        }

        Optional<BlockPos> bell = world.getPoiManager().findClosest(
                entry -> entry.is(PoiTypes.MEETING),
                center,
                radius,
                PoiManager.Occupancy.ANY
        );

        if (bell.isPresent() && box.isInside(bell.get())) {
            return bell.get();
        }

        int surfaceY = world.getHeight(Heightmap.Types.MOTION_BLOCKING, center.getX(), center.getZ());
        return new BlockPos(center.getX(), surfaceY, center.getZ());
    }

    /// Matches the chunk ring PointOfInterestStorage's own search scans around the centre.
    private static boolean chunksLoaded(ServerLevel world, BlockPos center, int radius) {
        int ringRadius = Math.floorDiv(radius, 16) + 1;
        int centerChunkX = center.getX() >> 4;
        int centerChunkZ = center.getZ() >> 4;
        for (int x = centerChunkX - ringRadius; x <= centerChunkX + ringRadius; x++) {
            for (int z = centerChunkZ - ringRadius; z <= centerChunkZ + ringRadius; z++) {
                if (world.getChunkSource().getChunkNow(x, z) == null) {
                    return false;
                }
            }
        }
        return true;
    }

    private static void removeGolems(ServerLevel world, BoundingBox box) {
        for (IronGolem golem : world.getEntitiesOfClass(IronGolem.class, toBox(box), golem -> !golem.isPlayerCreated() && !golem.hasCustomName())) {
            golem.discard();
        }
    }

    private static void lootChests(ServerLevel world, List<StructurePiece> pieces, VillageRecord record) {
        for (StructurePiece piece : pieces) {
            BoundingBox box = piece.getBoundingBox();

            if (!VillageState.boxLoaded(world, box)) {
                continue;
            }

            for (BlockPos pos : BlockPos.betweenClosed(
                    new BlockPos(box.minX(), box.minY(), box.minZ()),
                    new BlockPos(box.maxX(), box.maxY(), box.maxZ())
            )) {
                if (isLootrContainer(world, pos)) {
                    continue;
                }

                if (!(world.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity container)) {
                    continue;
                }

                // Only unopened village loot; a player-emptied or player-placed chest keeps its contents.
                if (container.getLootTable() == null) {
                    continue;
                }

                container.unpackLootTable(null);
                for (int i = 0; i < container.getContainerSize(); i++) {
                    ItemStack stack = container.getItem(i);

                    if (!stack.isEmpty()) {
                        record.stash.add(stack.copy());
                        container.setItem(i, ItemStack.EMPTY);
                    }
                }
                container.setChanged();
            }
        }
    }

    /// Lootr replaces the chest with a per-player container under its own namespace; leave it alone.
    private static boolean isLootrContainer(ServerLevel world, BlockPos pos) {
        Identifier id = BuiltInRegistries.BLOCK.getKey(world.getBlockState(pos).getBlock());
        return "lootr".equals(id.getNamespace());
    }

    private static void spawnGarrison(
            ServerLevel world,
            VillageRecord record,
            long key,
            BoundingBox box,
            List<BoundingBox> areas,
            OccupiedVillagesConfig config
    ) {
        record.perimeterMin = new BlockPos(box.minX(), box.minY(), box.minZ());
        record.perimeterMax = new BlockPos(box.maxX(), box.maxY(), box.maxZ());

        RandomSource random = world.getRandom();
        int count = config.garrisonMin + random.nextInt(config.garrisonMax - config.garrisonMin + 1);
        record.initialGarrison = count;
        int patrolCount = count / 3;
        List<EntityType<?>> pool = garrisonPool(world);
        int spawned = 0;

        for (int i = 0; i < count; i++) {
            BlockPos pos = randomVillageSurfacePos(world, areas, record.bellPos, random);

            if (pos == null) {
                continue;
            }

            GarrisonRole role = i < patrolCount ? GarrisonRole.PATROL : GarrisonRole.GUARD;

            if (spawnGarrisonMember(world, pool.get(random.nextInt(pool.size())), pos, key, role, record.perimeterMin, record.perimeterMax, record)) {
                spawned++;
            }
        }

        Raider leader = trySpawnLeader(world, record.bellPos);

        if (leader != null) {
            ((GarrisonMark) leader).occupiedVillages$setGarrison(key, record.bellPos, GarrisonRole.LEADER, record.perimeterMin, record.perimeterMax);
            record.garrison.add(new VillageRecord.GarrisonMember(leader.getUUID(), leader.blockPosition(), record.bellPos, GarrisonRole.LEADER));
            spawned++;
        }

        record.totalGarrisonSpawned = spawned;
    }

    private static Raider trySpawnLeader(ServerLevel world, BlockPos anchor) {
        BlockPos pos = randomSurfacePos(world, anchor, 4, world.getRandom(), true);

        if (pos == null) {
            return null;
        }

        Entity leaderEntity = EntityTypes.PILLAGER.spawn(world, pos, EntitySpawnReason.EVENT);

        if (!(leaderEntity instanceof Raider leader)) {
            return null;
        }

        leader.setPersistenceRequired();
        leader.setCanJoinRaid(false);
        leader.setCustomName(Component.translatableWithFallback("occupied_villages.entity.garrison_captain", "Garrison Captain"));
        leader.setCustomNameVisible(true);
        leader.setItemSlot(EquipmentSlot.HEAD, Raid.getOminousBannerInstance(leader.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN)));
        leader.setDropChance(EquipmentSlot.HEAD, 0.0f);
        leader.setPatrolLeader(false);
        return leader;
    }

    private static boolean spawnGarrisonMember(
            ServerLevel world,
            EntityType<?> type,
            BlockPos pos,
            long key,
            GarrisonRole role,
            BlockPos perimeterMin,
            BlockPos perimeterMax,
            VillageRecord record
    ) {
        Entity spawned = type.spawn(world, pos, EntitySpawnReason.EVENT);

        if (!(spawned instanceof Raider raider)) {
            return false;
        }

        raider.setPersistenceRequired();
        raider.setCanJoinRaid(false);
        ((GarrisonMark) raider).occupiedVillages$setGarrison(key, raider.blockPosition(), role, perimeterMin, perimeterMax);
        record.garrison.add(new VillageRecord.GarrisonMember(raider.getUUID(), raider.blockPosition(), raider.blockPosition(), role));

        if (type == EntityTypes.EVOKER) {
            record.hadEvoker = true;
        }

        return true;
    }

    private static List<EntityType<?>> garrisonPool(ServerLevel world) {
        List<EntityType<?>> pool = new ArrayList<>();
        for (Holder<EntityType<?>> entry : BuiltInRegistries.ENTITY_TYPE.getTagOrEmpty(GarrisonTags.GARRISON)) {
            addIfRaider(world, pool, entry.value());
        }

        if (world.getDifficulty() == Difficulty.HARD) {
            for (Holder<EntityType<?>> entry : BuiltInRegistries.ENTITY_TYPE.getTagOrEmpty(GarrisonTags.GARRISON_HARD)) {
                addIfRaider(world, pool, entry.value());
            }
        }

        if (pool.isEmpty()) {
            pool.add(EntityTypes.PILLAGER);
        }

        return pool;
    }

    private static void addIfRaider(ServerLevel world, List<EntityType<?>> pool, EntityType<?> type) {
        if (isRaiderType(world, type)) {
            pool.add(type);
        }
    }

    /// Vanilla raiders are tagged; a modded type outside the tag is probed once by construction and cached.
    private static boolean isRaiderType(ServerLevel world, EntityType<?> type) {
        if (type.builtInRegistryHolder().is(EntityTypeTags.RAIDERS)) {
            return true;
        }

        return RAIDER_TYPE_CACHE.computeIfAbsent(type, t -> {
            try {
                return t.create(world, EntitySpawnReason.EVENT) instanceof Raider;
            } catch (Exception e) {
                return false;
            }
        });
    }

    private static BlockPos randomSurfacePos(
            ServerLevel world,
            BlockPos center,
            int radius,
            RandomSource random,
            boolean nearAnchorHeight
    ) {
        int anchorGroundY = nearAnchorHeight ? groundYBelow(world, center) : center.getY();

        for (int attempt = 0; attempt < 10; attempt++) {
            int x = center.getX() + random.nextIntBetweenInclusive(-radius, radius);
            int z = center.getZ() + random.nextIntBetweenInclusive(-radius, radius);
            BlockPos pos = surfaceSpot(world, x, z, nearAnchorHeight, anchorGroundY);

            if (pos != null) {
                return pos;
            }
        }
        return null;
    }

    private static BlockPos randomVillageSurfacePos(
            ServerLevel world,
            List<BoundingBox> areas,
            BlockPos anchor,
            RandomSource random
    ) {
        int anchorGroundY = groundYBelow(world, anchor);

        for (int attempt = 0; attempt < VILLAGE_SPAWN_ATTEMPTS; attempt++) {
            BoundingBox area = areas.get(random.nextInt(areas.size()));
            int x = random.nextIntBetweenInclusive(area.minX(), area.maxX());
            int z = random.nextIntBetweenInclusive(area.minZ(), area.maxZ());
            BlockPos pos = surfaceSpot(world, x, z, true, anchorGroundY);

            if (pos != null) {
                return pos;
            }
        }
        return null;
    }

    @Nullable
    private static BlockPos surfaceSpot(ServerLevel world, int x, int z, boolean nearAnchorHeight, int anchorGroundY) {
        if (world.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) {
            return null;
        }

        int y = world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);

        if (nearAnchorHeight && (y < anchorGroundY - SPAWN_BELOW_ANCHOR || y > anchorGroundY + SPAWN_ABOVE_ANCHOR)) {
            return null;
        }

        BlockPos pos = new BlockPos(x, y, z);
        // The heightmap stops at the surface of a lake. This check rejects such a spot.
        if (!world.getFluidState(pos).isEmpty() || !world.getFluidState(pos.below()).isEmpty()) {
            return null;
        }

        return pos;
    }

    private static List<BoundingBox> villagePieceBoxes(@Nullable StructureStart start, BoundingBox fallback) {
        List<BoundingBox> boxes = new ArrayList<>();

        if (start != null) {
            for (StructurePiece piece : start.getPieces()) {
                if (piece instanceof PoolElementStructurePiece) {
                    boxes.add(piece.getBoundingBox());
                }
            }
        }

        return boxes.isEmpty() ? List.of(fallback) : boxes;
    }

    @Nullable
    private static StructureStart findVillageStart(ServerLevel world, BlockPos pos) {
        if (!villageStartsLoaded(world, pos)) {
            return null;
        }

        StructureStart start = world.structureManager().getStructureWithPieceAt(pos, StructureTags.VILLAGE);
        return start.isValid() ? start : null;
    }

    private static BoundingBox perimeterBox(VillageRecord record) {
        return new BoundingBox(
                record.perimeterMin.getX(),
                record.perimeterMin.getY(),
                record.perimeterMin.getZ(),
                record.perimeterMax.getX(),
                record.perimeterMax.getY(),
                record.perimeterMax.getZ()
        );
    }

    /// Finds the standing height below a bell that can hang above a well.
    private static int groundYBelow(ServerLevel world, BlockPos anchor) {
        if (world.getChunkSource().getChunkNow(anchor.getX() >> 4, anchor.getZ() >> 4) == null) {
            return anchor.getY();
        }

        for (int depth = 1; depth <= GROUND_SEARCH_DEPTH; depth++) {
            BlockPos pos = anchor.below(depth);

            if (!world.getBlockState(pos).getCollisionShape(world, pos).isEmpty()) {
                return pos.getY() + 1;
            }
        }
        return anchor.getY();
    }

    private static AABB toBox(BoundingBox box) {
        return new AABB(box.minX(), box.minY(), box.minZ(), box.maxX() + 1, box.maxY() + 1, box.maxZ() + 1);
    }
}
