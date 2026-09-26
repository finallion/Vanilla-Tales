package com.lion.occupiedvillages.village;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.Registries;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.Property;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/// One occupied or liberated village. Every field has a fallback so an older save keeps loading.
public final class VillageRecord {
    public VillageStatus status = VillageStatus.OCCUPIED;
    public BlockPos bellPos = BlockPos.ORIGIN;
    public BlockPos perimeterMin = BlockPos.ORIGIN;
    public BlockPos perimeterMax = BlockPos.ORIGIN;
    public int initialGarrison;
    public int totalGarrisonSpawned;
    public boolean reinforcementDone;
    public boolean pausedForPeaceful;
    public long alarmCooldownUntil;
    // Blocks re-entry of tryTriggerAlarm through setTarget. Not saved.
    public transient boolean alarmInProgress;
    public final List<GarrisonMember> garrison = new ArrayList<>();
    public final Set<UUID> contributors = new HashSet<>();
    public final List<DoorRecord> replacedDoors = new ArrayList<>();
    public final Set<UUID> captives = new HashSet<>();
    public final List<ItemStack> stash = new ArrayList<>();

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

    public NbtCompound toNbt() {
        NbtCompound nbt = new NbtCompound();
        nbt.putString("Status", status.name());
        nbt.putLong("Bell", bellPos.asLong());
        nbt.putLong("PerimeterMin", perimeterMin.asLong());
        nbt.putLong("PerimeterMax", perimeterMax.asLong());
        nbt.putInt("InitialGarrison", initialGarrison);
        nbt.putInt("TotalGarrisonSpawned", totalGarrisonSpawned);
        nbt.putBoolean("ReinforcementDone", reinforcementDone);
        nbt.putBoolean("PausedForPeaceful", pausedForPeaceful);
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
            stashList.add(stack.writeNbt(new NbtCompound()));
        }
        nbt.put("Stash", stashList);

        return nbt;
    }

    public static VillageRecord fromNbt(NbtCompound nbt) {
        VillageRecord record = new VillageRecord();
        try {
            record.status = VillageStatus.valueOf(nbt.getString("Status"));
        } catch (IllegalArgumentException e) {
            record.status = VillageStatus.OCCUPIED;
        }
        record.bellPos = BlockPos.fromLong(nbt.getLong("Bell"));
        if (nbt.contains("PerimeterMin")) record.perimeterMin = BlockPos.fromLong(nbt.getLong("PerimeterMin"));
        if (nbt.contains("PerimeterMax")) record.perimeterMax = BlockPos.fromLong(nbt.getLong("PerimeterMax"));
        record.initialGarrison = nbt.getInt("InitialGarrison");
        record.totalGarrisonSpawned = nbt.contains("TotalGarrisonSpawned") ? nbt.getInt("TotalGarrisonSpawned") : record.initialGarrison;
        record.reinforcementDone = nbt.getBoolean("ReinforcementDone");
        record.pausedForPeaceful = nbt.getBoolean("PausedForPeaceful");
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
            } catch (Exception ignored) {
            }
        }

        for (NbtElement element : nbt.getList("Contributors", NbtElement.COMPOUND_TYPE)) {
            try {
                record.contributors.add(((NbtCompound) element).getUuid("Uuid"));
            } catch (Exception ignored) {
            }
        }

        for (NbtElement element : nbt.getList("Captives", NbtElement.COMPOUND_TYPE)) {
            try {
                record.captives.add(((NbtCompound) element).getUuid("Uuid"));
            } catch (Exception ignored) {
            }
        }

        for (NbtElement element : nbt.getList("Doors", NbtElement.COMPOUND_TYPE)) {
            try {
                NbtCompound entry = (NbtCompound) element;
                long pos = entry.getLong("Pos");
                BlockState lower = blockStateFromNbt(entry.getCompound("Lower"));
                BlockState upper = blockStateFromNbt(entry.getCompound("Upper"));
                record.replacedDoors.add(new DoorRecord(pos, lower, upper));
            } catch (Exception ignored) {
            }
        }

        for (NbtElement element : nbt.getList("Stash", NbtElement.COMPOUND_TYPE)) {
            try {
                ItemStack stack = ItemStack.fromNbt((NbtCompound) element);
                if (!stack.isEmpty()) record.stash.add(stack);
            } catch (Exception ignored) {
            }
        }

        return record;
    }

    private static BlockState blockStateFromNbt(NbtCompound nbt) {
        if (!nbt.contains("Name")) return Blocks.AIR.getDefaultState();
        Block block = Registries.BLOCK.get(new Identifier(nbt.getString("Name")));
        BlockState state = block.getDefaultState();
        if (nbt.contains("Properties")) {
            NbtCompound properties = nbt.getCompound("Properties");
            StateManager<Block, BlockState> stateManager = block.getStateManager();
            for (String key : properties.getKeys()) {
                Property<?> property = stateManager.getProperty(key);
                if (property != null) {
                    state = withProperty(state, property, properties.getString(key));
                }
            }
        }
        return state;
    }

    private static <T extends Comparable<T>> BlockState withProperty(BlockState state, Property<T> property, String value) {
        Optional<T> parsed = property.parse(value);
        return parsed.map(v -> state.with(property, v)).orElse(state);
    }
}
