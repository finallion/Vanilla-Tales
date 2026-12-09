package com.lion.occupiedvillages.village;

import com.lion.occupiedvillages.OccupiedVillages;
import com.lion.occupiedvillages.util.DataFix;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.datafixer.TypeReferences;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtLong;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/// One occupied or liberated village. Every field has a fallback so an older save keeps loading.
public final class VillageRecord {
    public VillageStatus status = VillageStatus.OCCUPIED;
    public BlockPos bellPos = BlockPos.ORIGIN;
    public BlockPos perimeterMin = BlockPos.ORIGIN;
    public BlockPos perimeterMax = BlockPos.ORIGIN;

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

        public BlockBox toBox() {
            BlockPos min = BlockPos.fromLong(minPos);
            BlockPos max = BlockPos.fromLong(maxPos);
            return new BlockBox(min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ());
        }
    }

    public NbtCompound toNbt(RegistryWrapper.WrapperLookup registries) {
        NbtCompound nbt = new NbtCompound();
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

        NbtList garrisonList = new NbtList();
        for (GarrisonMember member : garrison) {
            NbtCompound entry = new NbtCompound();
            entry.putUuid("Uuid", member.uuid);
            entry.putLong("LastPos", member.lastPos.asLong());
            entry.putLong("Post", member.post.asLong());
            entry.putString("Role", member.role.name());
            entry.putBoolean("Pending", member.pending);
            garrisonList.add(entry);
        }
        nbt.put("Garrison", garrisonList);

        NbtList contributorList = new NbtList();
        for (UUID uuid : contributors) {
            NbtCompound entry = new NbtCompound();
            entry.putUuid("Uuid", uuid);
            contributorList.add(entry);
        }
        nbt.put("Contributors", contributorList);

        NbtList captiveList = new NbtList();
        for (UUID uuid : captives) {
            NbtCompound entry = new NbtCompound();
            entry.putUuid("Uuid", uuid);
            captiveList.add(entry);
        }
        nbt.put("Captives", captiveList);

        NbtList doorList = new NbtList();
        for (DoorRecord door : replacedDoors) {
            NbtCompound entry = new NbtCompound();
            entry.putLong("Pos", door.lowerPos);
            entry.put("Lower", NbtHelper.fromBlockState(door.lower));
            entry.put("Upper", NbtHelper.fromBlockState(door.upper));
            doorList.add(entry);
        }
        nbt.put("Doors", doorList);

        NbtList stashList = new NbtList();
        for (ItemStack stack : stash) {
            if (!stack.isEmpty()) {
                stashList.add(stack.encode(registries));
            }
        }
        nbt.put("Stash", stashList);

        NbtList housesList = new NbtList();
        for (HousePiece house : houses) {
            NbtCompound entry = new NbtCompound();
            entry.putLong("Min", house.minPos);
            entry.putLong("Max", house.maxPos);
            entry.putBoolean("Processed", house.processed);
            entry.putBoolean("Barred", house.barred);
            housesList.add(entry);
        }
        nbt.put("Houses", housesList);

        NbtList barredBedsList = new NbtList();
        for (long pos : barredBeds) {
            barredBedsList.add(NbtLong.of(pos));
        }
        nbt.put("BarredBeds", barredBedsList);

        NbtList unplacedList = new NbtList();
        for (UUID uuid : unplaced) {
            NbtCompound entry = new NbtCompound();
            entry.putUuid("Uuid", uuid);
            unplacedList.add(entry);
        }
        nbt.put("Unplaced", unplacedList);

        return nbt;
    }

    public static VillageRecord fromNbt(
            long villageKey,
            NbtCompound nbt,
            RegistryWrapper.WrapperLookup registries,
            int fromVersion
    ) {
        VillageRecord record = new VillageRecord();
        try {
            record.status = VillageStatus.valueOf(nbt.getString("Status"));
        } catch (IllegalArgumentException e) {
            record.status = VillageStatus.OCCUPIED;
        }
        record.bellPos = BlockPos.fromLong(nbt.getLong("Bell"));

        if (nbt.contains("PerimeterMin")) {
            record.perimeterMin = BlockPos.fromLong(nbt.getLong("PerimeterMin"));
        }

        if (nbt.contains("PerimeterMax")) {
            record.perimeterMax = BlockPos.fromLong(nbt.getLong("PerimeterMax"));
        }

        record.initialGarrison = nbt.getInt("InitialGarrison");
        record.totalGarrisonSpawned = nbt.contains("TotalGarrisonSpawned") ? nbt.getInt("TotalGarrisonSpawned") : record.initialGarrison;
        record.reinforcementDone = nbt.getBoolean("ReinforcementDone");
        record.pausedForPeaceful = nbt.getBoolean("PausedForPeaceful");
        record.hadEvoker = nbt.getBoolean("HadEvoker");
        record.alarmCooldownUntil = nbt.getLong("AlarmCooldownUntil");

        for (NbtElement element : nbt.getList("Garrison", NbtElement.COMPOUND_TYPE)) {
            try {
                NbtCompound entry = (NbtCompound) element;
                UUID uuid = entry.getUuid("Uuid");
                BlockPos lastPos = BlockPos.fromLong(entry.getLong("LastPos"));
                BlockPos post = BlockPos.fromLong(entry.getLong("Post"));
                GarrisonRole role = GarrisonRole.fromString(entry.getString("Role"));
                GarrisonMember member = new GarrisonMember(uuid, lastPos, post, role);
                member.pending = entry.getBoolean("Pending");
                record.garrison.add(member);
            } catch (Exception e) {
                OccupiedVillages.LOGGER.warn("Skipping malformed garrison member in village {}", villageKey, e);
            }
        }

        for (NbtElement element : nbt.getList("Contributors", NbtElement.COMPOUND_TYPE)) {
            try {
                record.contributors.add(((NbtCompound) element).getUuid("Uuid"));
            } catch (Exception e) {
                OccupiedVillages.LOGGER.warn("Skipping malformed contributor in village {}", villageKey, e);
            }
        }

        for (NbtElement element : nbt.getList("Captives", NbtElement.COMPOUND_TYPE)) {
            try {
                record.captives.add(((NbtCompound) element).getUuid("Uuid"));
            } catch (Exception e) {
                OccupiedVillages.LOGGER.warn("Skipping malformed captive in village {}", villageKey, e);
            }
        }

        RegistryWrapper.Impl<Block> blockLookup = registries.getWrapperOrThrow(RegistryKeys.BLOCK);
        for (NbtElement element : nbt.getList("Doors", NbtElement.COMPOUND_TYPE)) {
            try {
                NbtCompound entry = (NbtCompound) element;
                long pos = entry.getLong("Pos");
                NbtCompound lowerNbt = DataFix.update(TypeReferences.BLOCK_STATE, entry.getCompound("Lower"), fromVersion);
                NbtCompound upperNbt = DataFix.update(TypeReferences.BLOCK_STATE, entry.getCompound("Upper"), fromVersion);
                BlockState lower = NbtHelper.toBlockState(blockLookup, lowerNbt);
                BlockState upper = NbtHelper.toBlockState(blockLookup, upperNbt);
                // An unresolved block id decodes to air; a door is never air, so this entry is unrecoverable.
                if (lower.isAir() || upper.isAir()) {
                    continue;
                }

                record.replacedDoors.add(new DoorRecord(pos, lower, upper));
            } catch (Exception e) {
                OccupiedVillages.LOGGER.warn("Skipping malformed door record in village {}", villageKey, e);
            }
        }

        for (NbtElement element : nbt.getList("Stash", NbtElement.COMPOUND_TYPE)) {
            try {
                NbtCompound fixed = DataFix.update(TypeReferences.ITEM_STACK, (NbtCompound) element, fromVersion);
                ItemStack stack = ItemStack.fromNbt(registries, fixed).orElse(ItemStack.EMPTY);

                if (!stack.isEmpty()) {
                    record.stash.add(stack);
                }
            } catch (Exception e) {
                OccupiedVillages.LOGGER.warn("Skipping malformed stash item in village {}", villageKey, e);
            }
        }

        // A missing list here also means every house already counts as done.
        for (NbtElement element : nbt.getList("Houses", NbtElement.COMPOUND_TYPE)) {
            try {
                NbtCompound entry = (NbtCompound) element;
                HousePiece house = new HousePiece(entry.getLong("Min"), entry.getLong("Max"));
                house.processed = entry.getBoolean("Processed");
                house.barred = entry.getBoolean("Barred");
                record.houses.add(house);
            } catch (Exception e) {
                OccupiedVillages.LOGGER.warn("Skipping malformed house piece in village {}", villageKey, e);
            }
        }

        for (NbtElement element : nbt.getList("BarredBeds", NbtElement.LONG_TYPE)) {
            record.barredBeds.add(((NbtLong) element).longValue());
        }
        for (NbtElement element : nbt.getList("Unplaced", NbtElement.COMPOUND_TYPE)) {
            NbtCompound entry = (NbtCompound) element;

            if (entry.containsUuid("Uuid")) {
                record.unplaced.add(entry.getUuid("Uuid"));
            }
        }

        return record;
    }
}
