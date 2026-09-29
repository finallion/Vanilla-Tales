package com.lion.occupiedvillages.village;

import com.lion.occupiedvillages.access.CaptiveMark;
import com.lion.occupiedvillages.access.GarrisonMark;
import com.lion.occupiedvillages.config.OccupiedVillagesConfig;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.raid.RaiderEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.EntityTypeTags;
import net.minecraft.registry.tag.StructureTags;
import net.minecraft.server.network.ServerCommonNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructureStart;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.village.raid.Raid;
import net.minecraft.world.Difficulty;
import net.minecraft.world.Heightmap;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.poi.PointOfInterest;
import net.minecraft.world.poi.PointOfInterestStorage;
import net.minecraft.world.poi.PointOfInterestTypes;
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
    private static final int BED_DOOR_RADIUS_XZ = 8;
    private static final int BED_DOOR_RADIUS_Y = 4;
    private static final int MAX_BED_SEARCH_RADIUS = 128;

    public static boolean occupy(ServerWorld world, VillageState state, long key, StructureStart start, OccupiedVillagesConfig config) {
        if (state.isKnown(key)) return false;

        BlockBox box = villageBox(start);
        BlockPos bellPos = findBell(world, box);
        if (bellPos == null) return false;
        if (!VillageState.areaLoaded(world, bellPos, 32)) return false;

        VillageRecord record = new VillageRecord();
        record.bellPos = bellPos;

        removeGolems(world, box);
        lootChests(world, start.getChildren(), record);
        spawnGarrison(world, record, key, box, config);

        state.put(key, record);
        markNewCaptives(world, record, key);
        return true;
    }

    private static void markCaptive(MobEntity captive, long key, VillageRecord record) {
        ((CaptiveMark) captive).occupiedVillages$setCaptiveVillage(key);
        record.captives.add(captive.getUuid());
        if (captive instanceof VillagerEntity) {
            CaptiveHold.hold(captive);
            record.unplaced.add(captive.getUuid());
        } else {
            captive.setAiDisabled(true);
        }
    }

    /// Catches a villager the moment it loads or spawns inside an occupied village, before any raider sees it.
    public static void onEntityLoad(ServerWorld world, Entity entity) {
        if (entity instanceof GarrisonMark garrison && garrison.occupiedVillages$isGarrison()) {
            VillageRecord record = VillageState.get(world).get(garrison.occupiedVillages$getGarrisonVillage());
            // A garrison member that was unloaded during a liberation leaves as soon as it loads.
            if (record == null || record.status == VillageStatus.LIBERATED) world.getServer().execute(entity::discard);
            return;
        }
        if (!(entity instanceof MobEntity mob) || ((CaptiveMark) mob).occupiedVillages$isCaptive()) return;
        if (!Registries.ENTITY_TYPE.getEntry(mob.getType()).isIn(GarrisonTags.CAPTIVES)) return;
        VillageState state = VillageState.get(world);
        Long key = state.occupiedKeyAt(mob.getBlockPos());
        if (key == null) return;
        markCaptive(mob, key, state.get(key));
        state.markDirty();
    }

    public static boolean tickCaptives(ServerWorld world, VillageRecord record, long key) {
        boolean changed = markNewCaptives(world, record, key);
        for (UUID uuid : record.captives) {
            if (holdCaptive(world, record, uuid)) changed = true;
        }
        return changed;
    }

    private static boolean markNewCaptives(ServerWorld world, VillageRecord record, long key) {
        Box searchBox = toBox(new BlockBox(record.perimeterMin.getX(), record.perimeterMin.getY(), record.perimeterMin.getZ(),
            record.perimeterMax.getX(), record.perimeterMax.getY(), record.perimeterMax.getZ()));
        List<MobEntity> found = world.getEntitiesByClass(MobEntity.class, searchBox,
            entity -> Registries.ENTITY_TYPE.getEntry(entity.getType()).isIn(GarrisonTags.CAPTIVES)
                && !((CaptiveMark) entity).occupiedVillages$isCaptive());
        boolean changed = false;
        for (MobEntity captive : found) {
            markCaptive(captive, key, record);
            changed = true;
        }
        return changed;
    }

    private static boolean holdCaptive(ServerWorld world, VillageRecord record, UUID uuid) {
        Entity entity = world.getEntity(uuid);
        if (!(entity instanceof MobEntity captive) || !captive.isAlive()) return false;
        CaptiveHold.hold(captive);
        // A captive villager keeps its AI; only its walking speed is zero.
        if (captive instanceof VillagerEntity && captive.isAiDisabled()) captive.setAiDisabled(false);
        boolean changed = record.unplaced.contains(uuid) && placeInHouse(world, record, captive);
        BlockPos bed = ownBedPos(world, captive);
        if (bed != null && record.contains(bed) && barNearestDoorNearBed(world, record, bed)) changed = true;
        return changed;
    }

    /// Moves a new captive next to its bed and bars the nearest door in the same step. Retries until both are ready.
    private static boolean placeInHouse(ServerWorld world, VillageRecord record, MobEntity captive) {
        BlockPos bed = ownBedPos(world, captive);
        if (bed == null || !record.contains(bed)) {
            BlockPos villageCenter = new BlockPos((record.perimeterMin.getX() + record.perimeterMax.getX()) / 2, captive.getBlockY(),
                (record.perimeterMin.getZ() + record.perimeterMax.getZ()) / 2);
            int radius = Math.min(MAX_BED_SEARCH_RADIUS, Math.max(record.perimeterMax.getX() - villageCenter.getX(),
                record.perimeterMax.getZ() - villageCenter.getZ()));
            if (!VillageState.areaLoaded(world, villageCenter, radius)) return false;
            BlockPos from = captive.getBlockPos();
            bed = world.getPointOfInterestStorage()
                .getInSquare(entry -> entry.matchesKey(PointOfInterestTypes.HOME), villageCenter, radius, PointOfInterestStorage.OccupationStatus.ANY)
                .map(PointOfInterest::getPos)
                .filter(record::contains)
                .min(Comparator.comparingDouble(pos -> pos.getSquaredDistance(from)))
                .orElse(null);
        }
        if (bed == null) {
            record.unplaced.remove(captive.getUuid());
            return true;
        }
        if (!VillageState.areaLoaded(world, bed, 1)) return false;
        if (!doorLookupReady(world, bed)) return false;

        BlockPos spot = bed;
        for (BlockPos candidate : new BlockPos[]{bed.north(), bed.south(), bed.east(), bed.west()}) {
            if (world.getBlockState(candidate).isAir() && world.getBlockState(candidate.up()).isAir()
                && world.getBlockState(candidate.down()).isSolidBlock(world, candidate.down())) {
                spot = candidate;
                break;
            }
        }
        if (captive.hasVehicle()) captive.stopRiding();
        if (captive.isSleeping()) captive.wakeUp();
        captive.refreshPositionAndAngles(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, captive.getYaw(), captive.getPitch());
        captive.getNavigation().stop();
        captive.getBrain().forget(MemoryModuleType.WALK_TARGET);
        captive.getBrain().forget(MemoryModuleType.PATH);
        barNearestDoorNearBed(world, record, bed);
        record.unplaced.remove(captive.getUuid());
        return true;
    }

    @Nullable
    private static BlockPos ownBedPos(ServerWorld world, MobEntity captive) {
        // A mob with a goal AI, such as a modded guard, has no HOME memory at all.
        if (!captive.getBrain().hasMemoryModule(MemoryModuleType.HOME)) return null;
        Optional<GlobalPos> home = captive.getBrain().getOptionalMemory(MemoryModuleType.HOME);
        if (home == null || home.isEmpty() || home.get().dimension() != world.getRegistryKey()) return null;
        return home.get().pos();
    }

    private static boolean barNearestDoorNearBed(ServerWorld world, VillageRecord record, BlockPos bed) {
        long bedKey = bed.asLong();
        if (record.barredBeds.contains(bedKey)) return false;
        if (!doorLookupReady(world, bed)) return false;
        BlockPos nearestDoor = nearestDoorInBox(world, doorBox(world, bed), bed);
        record.barredBeds.add(bedKey);
        if (nearestDoor != null) barDoor(world, nearestDoor, record);
        return true;
    }

    private static boolean doorLookupReady(ServerWorld world, BlockPos bed) {
        return villageStartsLoaded(world, bed) && VillageState.boxLoaded(world, doorBox(world, bed));
    }

    /// The house piece that holds the bed. Outside every village piece, the search box around the bed.
    private static BlockBox doorBox(ServerWorld world, BlockPos bed) {
        BlockBox pieceBox = pieceBoxContaining(world, bed);
        return pieceBox != null ? pieceBox : doorSearchBox(bed);
    }

    private static BlockBox doorSearchBox(BlockPos bed) {
        return new BlockBox(bed.getX() - BED_DOOR_RADIUS_XZ, bed.getY() - BED_DOOR_RADIUS_Y, bed.getZ() - BED_DOOR_RADIUS_XZ,
            bed.getX() + BED_DOOR_RADIUS_XZ, bed.getY() + BED_DOOR_RADIUS_Y, bed.getZ() + BED_DOOR_RADIUS_XZ);
    }

    @Nullable
    private static BlockPos nearestDoorInBox(ServerWorld world, BlockBox box, BlockPos from) {
        BlockPos nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.iterate(
            new BlockPos(box.getMinX(), box.getMinY(), box.getMinZ()), new BlockPos(box.getMaxX(), box.getMaxY(), box.getMaxZ()))) {
            BlockState state = world.getBlockState(pos);
            if (!state.isIn(BlockTags.WOODEN_DOORS) || !state.contains(DoorBlock.HALF)
                || state.get(DoorBlock.HALF) != DoubleBlockHalf.LOWER) continue;
            double distance = pos.getSquaredDistance(from);
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = pos.toImmutable();
            }
        }
        return nearest;
    }

    private static boolean villageStartsLoaded(ServerWorld world, BlockPos pos) {
        if (!world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) return false;
        Registry<Structure> structures = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE);
        Map<Structure, LongSet> references = world.getStructureAccessor().getStructureReferences(pos);
        for (Map.Entry<Structure, LongSet> entry : references.entrySet()) {
            if (!structures.getEntry(entry.getKey()).isIn(StructureTags.VILLAGE)) continue;
            for (long startChunk : entry.getValue()) {
                if (!world.isChunkLoaded(ChunkPos.getPackedX(startChunk), ChunkPos.getPackedZ(startChunk))) return false;
            }
        }
        return true;
    }

    @Nullable
    private static BlockBox pieceBoxContaining(ServerWorld world, BlockPos pos) {
        Registry<Structure> structures = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE);
        for (StructureStart start : world.getStructureAccessor().getStructureStarts(new ChunkPos(pos),
                structure -> structures.getEntry(structure).isIn(StructureTags.VILLAGE))) {
            for (StructurePiece piece : start.getChildren()) {
                if (piece instanceof PoolStructurePiece && piece.getBoundingBox().contains(pos)) return piece.getBoundingBox();
            }
        }
        return null;
    }

    private static void barDoor(ServerWorld world, BlockPos pos, VillageRecord record) {
        BlockState state = world.getBlockState(pos);
        BlockPos upperPos = pos.up();
        BlockState upperState = world.getBlockState(upperPos);
        record.replacedDoors.add(new VillageRecord.DoorRecord(pos.asLong(), state, upperState));

        world.setBlockState(pos, Blocks.IRON_BARS.getDefaultState(), Block.NOTIFY_ALL);
        world.setBlockState(upperPos, Blocks.IRON_BARS.getDefaultState(), Block.NOTIFY_ALL);
        world.setBlockState(pos, Block.postProcessState(world.getBlockState(pos), world, pos), Block.NOTIFY_ALL);
        world.setBlockState(upperPos, Block.postProcessState(world.getBlockState(upperPos), world, upperPos), Block.NOTIFY_ALL);
    }

    public static int reinforce(ServerWorld world, VillageRecord record, long key, OccupiedVillagesConfig config) {
        int amount = (int) Math.ceil(record.initialGarrison / 2.0);
        BlockPos nearestPlayer = nearestPlayerPos(world, record.bellPos);
        BlockPos edge = farthestEdgePoint(record.perimeterMin, record.perimeterMax, nearestPlayer);
        List<EntityType<?>> pool = garrisonPool(world);
        Random random = world.getRandom();
        int spawned = 0;

        for (int i = 0; i < amount; i++) {
            BlockPos pos = randomSurfacePos(world, edge, 8, random);
            if (pos == null) continue;
            if (spawnGarrisonMember(world, pool.get(random.nextInt(pool.size())), pos, key, GarrisonRole.GUARD,
                record.perimeterMin, record.perimeterMax, record)) {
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
    public static void markMissingAsPending(ServerWorld world, VillageRecord record) {
        for (VillageRecord.GarrisonMember member : record.garrison) {
            if (!member.pending && world.getEntity(member.uuid) == null) {
                member.pending = true;
            }
        }
    }

    /// Resolves pending members once their last-known neighbourhood loads, never forcing a chunk load itself.
    public static boolean resolvePendingGarrison(ServerWorld world, VillageRecord record, long key) {
        Random random = world.getRandom();
        List<EntityType<?>> pool = null;
        boolean changed = false;

        for (VillageRecord.GarrisonMember member : record.garrison) {
            if (!member.pending) continue;
            if (!VillageState.neighborhoodLoaded(world, member.lastPos)) continue;

            if (world.getEntity(member.uuid) != null) {
                member.pending = false;
                changed = true;
                continue;
            }

            if (member.role == GarrisonRole.LEADER) {
                RaiderEntity leader = trySpawnLeader(world, member.post);
                if (leader == null) continue;
                ((GarrisonMark) leader).occupiedVillages$setGarrison(key, member.post, GarrisonRole.LEADER, record.perimeterMin, record.perimeterMax);
                member.uuid = leader.getUuid();
                member.lastPos = leader.getBlockPos();
                member.pending = false;
                changed = true;
                continue;
            }

            if (pool == null) pool = garrisonPool(world);
            BlockPos pos = randomSurfacePos(world, member.post, 8, random);
            if (pos == null) continue;
            EntityType<?> type = pool.get(random.nextInt(pool.size()));
            Entity spawned = type.spawn(world, pos, SpawnReason.EVENT);
            if (!(spawned instanceof RaiderEntity raider)) continue;
            raider.setPersistent();
            raider.setAbleToJoinRaid(false);
            ((GarrisonMark) raider).occupiedVillages$setGarrison(key, member.post, member.role, record.perimeterMin, record.perimeterMax);
            member.uuid = raider.getUuid();
            member.lastPos = raider.getBlockPos();
            member.pending = false;
            if (type == EntityType.EVOKER) record.hadEvoker = true;
            changed = true;
        }
        return changed;
    }

    /// Plays close to each listener, like the vanilla raid horn, so distance attenuation never mutes it.
    public static void playRaidHorn(ServerWorld world, BlockPos pos, double range) {
        Vec3d source = Vec3d.ofCenter(pos);
        long seed = world.getRandom().nextLong();
        for (ServerPlayerEntity player : world.getPlayers()) {
            Vec3d playerPos = player.getPos();
            double dx = source.x - playerPos.x;
            double dz = source.z - playerPos.z;
            double distance = Math.sqrt(dx * dx + dz * dz);
            if (distance > range) continue;
            double soundX = distance > 1.0E-4 ? playerPos.x + 13.0 / distance * dx : playerPos.x;
            double soundZ = distance > 1.0E-4 ? playerPos.z + 13.0 / distance * dz : playerPos.z;
            ((ServerCommonNetworkHandler) player.networkHandler).send(new PlaySoundS2CPacket(SoundEvents.EVENT_RAID_HORN, SoundCategory.NEUTRAL,
                soundX, playerPos.y, soundZ, 64.0f, 1.0f, seed), null);
        }
    }

    /// Only vanilla village pieces count, so an appended mineshaft never grows the box underground.
    private static BlockBox villageBox(StructureStart start) {
        List<BlockBox> pieceBoxes = new ArrayList<>();
        for (StructurePiece piece : start.getChildren()) {
            if (piece instanceof PoolStructurePiece) pieceBoxes.add(piece.getBoundingBox());
        }
        return BlockBox.encompass(pieceBoxes).orElseGet(start::getBoundingBox);
    }

    /// Null means the POI ring is not loaded yet; a village without a bell uses its centre.
    @Nullable
    private static BlockPos findBell(ServerWorld world, BlockBox box) {
        BlockPos center = box.getCenter();
        int radius = Math.max(box.getMaxX() - box.getMinX(), box.getMaxZ() - box.getMinZ()) / 2 + 8;
        if (!chunksLoaded(world, center, radius)) return null;
        Optional<BlockPos> bell = world.getPointOfInterestStorage().getNearestPosition(
            entry -> entry.matchesKey(PointOfInterestTypes.MEETING), center, radius, PointOfInterestStorage.OccupationStatus.ANY);
        if (bell.isPresent() && box.contains(bell.get())) return bell.get();
        int surfaceY = world.getTopY(Heightmap.Type.MOTION_BLOCKING, center.getX(), center.getZ());
        return new BlockPos(center.getX(), surfaceY, center.getZ());
    }

    /// Matches the chunk ring PointOfInterestStorage's own search scans around the centre.
    private static boolean chunksLoaded(ServerWorld world, BlockPos center, int radius) {
        int ringRadius = Math.floorDiv(radius, 16) + 1;
        int centerChunkX = center.getX() >> 4;
        int centerChunkZ = center.getZ() >> 4;
        for (int x = centerChunkX - ringRadius; x <= centerChunkX + ringRadius; x++) {
            for (int z = centerChunkZ - ringRadius; z <= centerChunkZ + ringRadius; z++) {
                if (!world.isChunkLoaded(x, z)) return false;
            }
        }
        return true;
    }

    private static void removeGolems(ServerWorld world, BlockBox box) {
        for (IronGolemEntity golem : world.getEntitiesByClass(IronGolemEntity.class, toBox(box), golem -> !golem.isPlayerCreated())) {
            golem.discard();
        }
    }

    private static void lootChests(ServerWorld world, List<StructurePiece> pieces, VillageRecord record) {
        for (StructurePiece piece : pieces) {
            BlockBox box = piece.getBoundingBox();
            if (!VillageState.boxLoaded(world, box)) continue;
            for (BlockPos pos : BlockPos.iterate(
                new BlockPos(box.getMinX(), box.getMinY(), box.getMinZ()), new BlockPos(box.getMaxX(), box.getMaxY(), box.getMaxZ()))) {
                if (isLootrContainer(world, pos)) continue;
                if (!(world.getBlockEntity(pos) instanceof LootableContainerBlockEntity container)) continue;
                // Only unopened village loot; a player-emptied or player-placed chest keeps its contents.
                if (container.getLootTable() == null) continue;
                container.generateLoot(null);
                for (int i = 0; i < container.size(); i++) {
                    ItemStack stack = container.getStack(i);
                    if (!stack.isEmpty()) {
                        record.stash.add(stack.copy());
                        container.setStack(i, ItemStack.EMPTY);
                    }
                }
                container.markDirty();
            }
        }
    }

    /// Lootr replaces the chest with a per-player container under its own namespace; leave it alone.
    private static boolean isLootrContainer(ServerWorld world, BlockPos pos) {
        Identifier id = Registries.BLOCK.getId(world.getBlockState(pos).getBlock());
        return "lootr".equals(id.getNamespace());
    }

    private static void spawnGarrison(ServerWorld world, VillageRecord record, long key, BlockBox box, OccupiedVillagesConfig config) {
        record.perimeterMin = new BlockPos(box.getMinX(), box.getMinY(), box.getMinZ());
        record.perimeterMax = new BlockPos(box.getMaxX(), box.getMaxY(), box.getMaxZ());

        Random random = world.getRandom();
        int count = config.garrisonMin + random.nextInt(config.garrisonMax - config.garrisonMin + 1);
        record.initialGarrison = count;
        int patrolCount = count / 3;
        List<EntityType<?>> pool = garrisonPool(world);
        int spawned = 0;

        for (int i = 0; i < count; i++) {
            BlockPos pos = randomSurfacePos(world, record.bellPos, 24, random);
            if (pos == null) continue;
            GarrisonRole role = i < patrolCount ? GarrisonRole.PATROL : GarrisonRole.GUARD;
            if (spawnGarrisonMember(world, pool.get(random.nextInt(pool.size())), pos, key, role, record.perimeterMin, record.perimeterMax, record)) {
                spawned++;
            }
        }

        RaiderEntity leader = trySpawnLeader(world, record.bellPos);
        if (leader != null) {
            ((GarrisonMark) leader).occupiedVillages$setGarrison(key, record.bellPos, GarrisonRole.LEADER, record.perimeterMin, record.perimeterMax);
            record.garrison.add(new VillageRecord.GarrisonMember(leader.getUuid(), leader.getBlockPos(), record.bellPos, GarrisonRole.LEADER));
            spawned++;
        }
        record.totalGarrisonSpawned = spawned;
    }

    private static RaiderEntity trySpawnLeader(ServerWorld world, BlockPos anchor) {
        BlockPos pos = randomSurfacePos(world, anchor, 4, world.getRandom());
        if (pos == null) return null;
        Entity leaderEntity = EntityType.PILLAGER.spawn(world, pos, SpawnReason.EVENT);
        if (!(leaderEntity instanceof RaiderEntity leader)) return null;
        leader.setPersistent();
        leader.setAbleToJoinRaid(false);
        leader.setCustomName(Text.translatableWithFallback("occupied_villages.entity.garrison_captain", "Garrison Captain"));
        leader.setCustomNameVisible(true);
        leader.equipStack(EquipmentSlot.HEAD, Raid.createOminousBanner(leader.getRegistryManager().getOrThrow(RegistryKeys.BANNER_PATTERN)));
        leader.setEquipmentDropChance(EquipmentSlot.HEAD, 0.0f);
        leader.setPatrolLeader(false);
        return leader;
    }

    private static boolean spawnGarrisonMember(ServerWorld world, EntityType<?> type, BlockPos pos, long key, GarrisonRole role,
                                                BlockPos perimeterMin, BlockPos perimeterMax, VillageRecord record) {
        Entity spawned = type.spawn(world, pos, SpawnReason.EVENT);
        if (!(spawned instanceof RaiderEntity raider)) return false;
        raider.setPersistent();
        raider.setAbleToJoinRaid(false);
        ((GarrisonMark) raider).occupiedVillages$setGarrison(key, raider.getBlockPos(), role, perimeterMin, perimeterMax);
        record.garrison.add(new VillageRecord.GarrisonMember(raider.getUuid(), raider.getBlockPos(), raider.getBlockPos(), role));
        if (type == EntityType.EVOKER) record.hadEvoker = true;
        return true;
    }

    private static List<EntityType<?>> garrisonPool(ServerWorld world) {
        List<EntityType<?>> pool = new ArrayList<>();
        for (RegistryEntry<EntityType<?>> entry : Registries.ENTITY_TYPE.iterateEntries(GarrisonTags.GARRISON)) {
            addIfRaider(world, pool, entry.value());
        }
        if (world.getDifficulty() == Difficulty.HARD) {
            for (RegistryEntry<EntityType<?>> entry : Registries.ENTITY_TYPE.iterateEntries(GarrisonTags.GARRISON_HARD)) {
                addIfRaider(world, pool, entry.value());
            }
        }
        if (pool.isEmpty()) pool.add(EntityType.PILLAGER);
        return pool;
    }

    private static void addIfRaider(ServerWorld world, List<EntityType<?>> pool, EntityType<?> type) {
        if (isRaiderType(world, type)) pool.add(type);
    }

    /// Vanilla raiders are tagged; a modded type outside the tag is probed once by construction and cached.
    private static boolean isRaiderType(ServerWorld world, EntityType<?> type) {
        if (type.isIn(EntityTypeTags.RAIDERS)) return true;
        return RAIDER_TYPE_CACHE.computeIfAbsent(type, t -> {
            try {
                return t.create(world, SpawnReason.EVENT) instanceof RaiderEntity;
            } catch (Exception e) {
                return false;
            }
        });
    }

    private static BlockPos randomSurfacePos(ServerWorld world, BlockPos center, int radius, Random random) {
        for (int attempt = 0; attempt < 10; attempt++) {
            int x = center.getX() + random.nextBetween(-radius, radius);
            int z = center.getZ() + random.nextBetween(-radius, radius);
            if (!world.getChunkManager().isChunkLoaded(x >> 4, z >> 4)) continue;
            int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z);
            BlockPos pos = new BlockPos(x, y, z);
            // MOTION_BLOCKING tops out at a lake's surface; a dry ground check rejects that spot.
            if (!world.getFluidState(pos).isEmpty() || !world.getFluidState(pos.down()).isEmpty()) continue;
            return pos;
        }
        return null;
    }

    private static BlockPos nearestPlayerPos(ServerWorld world, BlockPos pos) {
        var player = world.getClosestPlayer(pos.getX(), pos.getY(), pos.getZ(), -1.0, false);
        return player != null ? player.getBlockPos() : pos;
    }

    private static BlockPos farthestEdgePoint(BlockPos min, BlockPos max, BlockPos from) {
        BlockPos[] candidates = {
            new BlockPos((min.getX() + max.getX()) / 2, min.getY(), min.getZ()),
            new BlockPos((min.getX() + max.getX()) / 2, min.getY(), max.getZ()),
            new BlockPos(min.getX(), min.getY(), (min.getZ() + max.getZ()) / 2),
            new BlockPos(max.getX(), min.getY(), (min.getZ() + max.getZ()) / 2)
        };
        BlockPos best = candidates[0];
        double bestDistance = -1.0;
        for (BlockPos candidate : candidates) {
            double distance = candidate.getSquaredDistance(from);
            if (distance > bestDistance) {
                bestDistance = distance;
                best = candidate;
            }
        }
        return best;
    }

    private static Box toBox(BlockBox box) {
        return new Box(box.getMinX(), box.getMinY(), box.getMinZ(), box.getMaxX() + 1, box.getMaxY() + 1, box.getMaxZ() + 1);
    }
}
