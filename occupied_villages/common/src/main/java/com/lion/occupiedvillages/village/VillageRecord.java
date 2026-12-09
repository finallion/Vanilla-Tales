package com.lion.occupiedvillages.village;

import com.lion.occupiedvillages.OccupiedVillages;
import com.lion.occupiedvillages.util.DataFix;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/// One occupied or liberated village. Every field has a fallback so an older save keeps loading.
public final class VillageRecord {
    public VillageStatus status = VillageStatus.OCCUPIED;
    public BlockPos bellPos = BlockPos.ZERO;
    public BlockPos perimeterMin = BlockPos.ZERO;
    public BlockPos perimeterMax = BlockPos.ZERO;

    public boolean contains(BlockPos pos) {
        return pos.getX() >= perimeterMin.getX() && pos.getX() <= perimeterMax.getX()
            && pos.getY() >= perimeterMin.getY() && pos.getY() <= perimeterMax.getY()
            && pos.getZ() >= perimeterMin.getZ() && pos.getZ() <= perimeterMax.getZ();
    }

    public int initialGarrison;
    public int totalGarrisonSpawned;
    public boolean reinforcementDone;
    public boolean pausedForPeaceful;
    public boolean hadEvoker;
    public long alarmCooldownUntil;
    // Blocks re-entry of tryTriggerAlarm through setTarget. Not saved.
    public transient boolean alarmInProgress;
    // Not saved: a reload just makes the next free-captive check happen a little sooner.
    public transient long lastFreeCaptiveCheck;
    public final List<GarrisonMember> garrison = new ArrayList<>();
    public final Set<UUID> contributors = new HashSet<>();
    public final List<DoorRecord> replacedDoors = new ArrayList<>();
    public final Set<UUID> captives = new HashSet<>();
    public final List<ItemStack> stash = new ArrayList<>();
    public final List<HousePiece> houses = new ArrayList<>();
    public final Set<Long> barredBeds = new HashSet<>();
    public final Set<UUID> unplaced = new HashSet<>();

    public static final class GarrisonMember {
        public UUID uuid;
        public BlockPos lastPos;
        public BlockPos post;
        public GarrisonRole role = GarrisonRole.GUARD;
        public boolean pending;

        public GarrisonMember(UUID uuid, BlockPos lastPos, BlockPos post, GarrisonRole role) {
            this.uuid = uuid;
            this.lastPos = lastPos;
            this.post = post;
            this.role = role;
        }
    }

    public static final class DoorRecord {
        public long lowerPos;
        public BlockState lower;
        public BlockState upper;

        public DoorRecord(long lowerPos, BlockState lower, BlockState upper) {
            this.lowerPos = lowerPos;
            this.lower = lower;
            this.upper = upper;
        }
    }

    /// One structure piece, processed once its chunks load; barred once a captive is found inside.
    public static final class HousePiece {
        public long minPos;
        public long maxPos;
        public boolean processed;
        public boolean barred;

        public HousePiece(long minPos, long maxPos) {
            this.minPos = minPos;
            this.maxPos = maxPos;
        }

        public BoundingBox toBox() {
            BlockPos min = BlockPos.of(minPos);
            BlockPos max = BlockPos.of(maxPos);
            return new BoundingBox(min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ());
        }
    }

    public CompoundTag toNbt(RegistryOps<Tag> registries) {
        CompoundTag nbt = new CompoundTag();
        nbt.putString("Status", status.name());
        nbt.putLong("Bell", bellPos.asLong());
        nbt.putLong("PerimeterMin", perimeterMin.asLong());
        nbt.putLong("PerimeterMax", perimeterMax.asLong());
        nbt.putInt("InitialGarrison", initialGarrison);
        nbt.putInt("TotalGarrisonSpawned", totalGarrisonSpawned);
        nbt.putBoolean("ReinforcementDone", reinforcementDone);
        nbt.putBoolean("PausedForPeaceful", pausedForPeaceful);
        nbt.putBoolean("HadEvoker", hadEvoker);
        nbt.putLong("AlarmCooldownUntil", alarmCooldownUntil);

        ListTag garrisonList = new ListTag();
        for (GarrisonMember member : garrison) {
            CompoundTag entry = new CompoundTag();
            entry.store("Uuid", UUIDUtil.CODEC, member.uuid);
            entry.putLong("LastPos", member.lastPos.asLong());
            entry.putLong("Post", member.post.asLong());
            entry.putString("Role", member.role.name());
            entry.putBoolean("Pending", member.pending);
            garrisonList.add(entry);
        }
        nbt.put("Garrison", garrisonList);

        ListTag contributorList = new ListTag();
        for (UUID uuid : contributors) {
            CompoundTag entry = new CompoundTag();
            entry.store("Uuid", UUIDUtil.CODEC, uuid);
            contributorList.add(entry);
        }
        nbt.put("Contributors", contributorList);

        ListTag captiveList = new ListTag();
        for (UUID uuid : captives) {
            CompoundTag entry = new CompoundTag();
            entry.store("Uuid", UUIDUtil.CODEC, uuid);
            captiveList.add(entry);
        }
        nbt.put("Captives", captiveList);

        ListTag doorList = new ListTag();
        for (DoorRecord door : replacedDoors) {
            CompoundTag entry = new CompoundTag();
            entry.putLong("Pos", door.lowerPos);
            entry.put("Lower", NbtUtils.writeBlockState(door.lower));
            entry.put("Upper", NbtUtils.writeBlockState(door.upper));
            doorList.add(entry);
        }
        nbt.put("Doors", doorList);

        ListTag stashList = new ListTag();
        for (ItemStack stack : stash) {
            if (!stack.isEmpty()) {
                stashList.add(ItemStack.CODEC.encodeStart(registries, stack).getOrThrow());
            }
        }
        nbt.put("Stash", stashList);

        ListTag housesList = new ListTag();
        for (HousePiece house : houses) {
            CompoundTag entry = new CompoundTag();
            entry.putLong("Min", house.minPos);
            entry.putLong("Max", house.maxPos);
            entry.putBoolean("Processed", house.processed);
            entry.putBoolean("Barred", house.barred);
            housesList.add(entry);
        }
        nbt.put("Houses", housesList);

        ListTag barredBedsList = new ListTag();
        for (long pos : barredBeds) {
            barredBedsList.add(LongTag.valueOf(pos));
        }
        nbt.put("BarredBeds", barredBedsList);

        ListTag unplacedList = new ListTag();
        for (UUID uuid : unplaced) {
            CompoundTag entry = new CompoundTag();
            entry.store("Uuid", UUIDUtil.CODEC, uuid);
            unplacedList.add(entry);
        }
        nbt.put("Unplaced", unplacedList);

        return nbt;
    }

    public static VillageRecord fromNbt(
            long villageKey,
            CompoundTag nbt,
            RegistryOps<Tag> registries,
            int fromVersion
    ) {
        VillageRecord record = new VillageRecord();
        try {
            record.status = VillageStatus.valueOf(nbt.getStringOr("Status", ""));
        } catch (IllegalArgumentException e) {
            record.status = VillageStatus.OCCUPIED;
        }
        record.bellPos = BlockPos.of(nbt.getLongOr("Bell", 0L));

        if (nbt.contains("PerimeterMin")) {
            record.perimeterMin = BlockPos.of(nbt.getLongOr("PerimeterMin", 0L));
        }

        if (nbt.contains("PerimeterMax")) {
            record.perimeterMax = BlockPos.of(nbt.getLongOr("PerimeterMax", 0L));
        }

        record.initialGarrison = nbt.getIntOr("InitialGarrison", 0);
        record.totalGarrisonSpawned = nbt.getIntOr("TotalGarrisonSpawned", record.initialGarrison);
        record.reinforcementDone = nbt.getBooleanOr("ReinforcementDone", false);
        record.pausedForPeaceful = nbt.getBooleanOr("PausedForPeaceful", false);
        record.hadEvoker = nbt.getBooleanOr("HadEvoker", false);
        record.alarmCooldownUntil = nbt.getLongOr("AlarmCooldownUntil", 0L);

        for (Tag element : nbt.getListOrEmpty("Garrison")) {
            try {
                CompoundTag entry = (CompoundTag) element;
                UUID uuid = entry.read("Uuid", UUIDUtil.CODEC).orElseThrow();
                BlockPos lastPos = BlockPos.of(entry.getLongOr("LastPos", 0L));
                BlockPos post = BlockPos.of(entry.getLongOr("Post", 0L));
                GarrisonRole role = GarrisonRole.fromString(entry.getStringOr("Role", ""));
                GarrisonMember member = new GarrisonMember(uuid, lastPos, post, role);
                member.pending = entry.getBooleanOr("Pending", false);
                record.garrison.add(member);
            } catch (Exception e) {
                OccupiedVillages.LOGGER.warn("Skipping malformed garrison member in village {}", villageKey, e);
            }
        }

        for (Tag element : nbt.getListOrEmpty("Contributors")) {
            try {
                record.contributors.add(((CompoundTag) element).read("Uuid", UUIDUtil.CODEC).orElseThrow());
            } catch (Exception e) {
                OccupiedVillages.LOGGER.warn("Skipping malformed contributor in village {}", villageKey, e);
            }
        }

        for (Tag element : nbt.getListOrEmpty("Captives")) {
            try {
                record.captives.add(((CompoundTag) element).read("Uuid", UUIDUtil.CODEC).orElseThrow());
            } catch (Exception e) {
                OccupiedVillages.LOGGER.warn("Skipping malformed captive in village {}", villageKey, e);
            }
        }

        HolderGetter<Block> blockLookup = registries.getter(Registries.BLOCK).orElseThrow();
        for (Tag element : nbt.getListOrEmpty("Doors")) {
            try {
                CompoundTag entry = (CompoundTag) element;
                long pos = entry.getLongOr("Pos", 0L);
                CompoundTag lowerNbt = DataFix.update(References.BLOCK_STATE, entry.getCompoundOrEmpty("Lower"), fromVersion);
                CompoundTag upperNbt = DataFix.update(References.BLOCK_STATE, entry.getCompoundOrEmpty("Upper"), fromVersion);
                BlockState lower = NbtUtils.readBlockState(blockLookup, lowerNbt);
                BlockState upper = NbtUtils.readBlockState(blockLookup, upperNbt);
                // An unresolved block id decodes to air; a door is never air, so this entry is unrecoverable.
                if (lower.isAir() || upper.isAir()) {
                    continue;
                }

                record.replacedDoors.add(new DoorRecord(pos, lower, upper));
            } catch (Exception e) {
                OccupiedVillages.LOGGER.warn("Skipping malformed door record in village {}", villageKey, e);
            }
        }

        for (Tag element : nbt.getListOrEmpty("Stash")) {
            try {
                CompoundTag fixed = DataFix.update(References.ITEM_STACK, (CompoundTag) element, fromVersion);
                ItemStack stack = ItemStack.CODEC.parse(registries, fixed)
                        .resultOrPartial(error -> OccupiedVillages.LOGGER.warn("Stash item in village {}: {}", villageKey, error))
                        .orElse(ItemStack.EMPTY);

                if (!stack.isEmpty()) {
                    record.stash.add(stack);
                }
            } catch (Exception e) {
                OccupiedVillages.LOGGER.warn("Skipping malformed stash item in village {}", villageKey, e);
            }
        }

        // A missing list here also means every house already counts as done.
        for (Tag element : nbt.getListOrEmpty("Houses")) {
            try {
                CompoundTag entry = (CompoundTag) element;
                HousePiece house = new HousePiece(entry.getLongOr("Min", 0L), entry.getLongOr("Max", 0L));
                house.processed = entry.getBooleanOr("Processed", false);
                house.barred = entry.getBooleanOr("Barred", false);
                record.houses.add(house);
            } catch (Exception e) {
                OccupiedVillages.LOGGER.warn("Skipping malformed house piece in village {}", villageKey, e);
            }
        }

        for (Tag element : nbt.getListOrEmpty("BarredBeds")) {
            if (element instanceof LongTag value) {
                record.barredBeds.add(value.longValue());
            }
        }
        for (Tag element : nbt.getListOrEmpty("Unplaced")) {
            if (!(element instanceof CompoundTag entry)) {
                continue;
            }

            entry.read("Uuid", UUIDUtil.CODEC).ifPresent(record.unplaced::add);
        }

        return record;
    }
}
