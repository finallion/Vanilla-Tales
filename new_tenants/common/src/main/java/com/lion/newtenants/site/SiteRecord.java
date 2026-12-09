package com.lion.newtenants.site;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtList;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

public final class SiteRecord {
    public static final long NO_TIME = -1L;

    public String structure = "";
    public Variant variant = Variant.FRIENDLY;
    public boolean spawned;
    public boolean resolved;
    public final List<UUID> tenants = new ArrayList<>();
    public final List<UUID> companions = new ArrayList<>();
    @Nullable
    public UUID leader;
    public long lastDeath = NO_TIME;
    public long lastDawn = NO_TIME;
    @Nullable
    public BlockBox box;
    public boolean dropped;
    public int spawnTries;
    public boolean empty;
    public boolean lit;
    public final List<BlockPos> lights = new ArrayList<>();
    public final Set<Integer> litPieces = new TreeSet<>();
    public final List<BlockPos> beds = new ArrayList<>();
    public final Set<Integer> furnishedPieces = new TreeSet<>();
    public final BlockJournal changes = new BlockJournal();
    public boolean lootChests;
    private final Map<UUID, BlockPos> homes = new LinkedHashMap<>();
    private int movedIn;

    public void writeNbt(NbtCompound nbt) {
        nbt.putBoolean("Empty", empty);
        nbt.putBoolean("Lit", lit);
        nbt.putBoolean("LootChests", lootChests);

        if (!lights.isEmpty()) {
            nbt.putLongArray("Lights", pack(lights));
        }

        if (!litPieces.isEmpty()) {
            nbt.putIntArray("LitPieces", litPieces.stream()
                    .mapToInt(Integer::intValue)
                    .toArray());
        }

        if (!beds.isEmpty()) {
            nbt.putLongArray("Beds", pack(beds));
        }

        if (!furnishedPieces.isEmpty()) {
            nbt.putIntArray("FurnishedPieces", furnishedPieces.stream()
                    .mapToInt(Integer::intValue)
                    .toArray());
        }

        changes.writeNbt(nbt, "Changes");

        nbt.putString("Structure", structure);
        nbt.putString("Variant", variant.id());
        nbt.putBoolean("Spawned", spawned);
        nbt.putBoolean("Resolved", resolved);
        NbtList list = new NbtList();
        for (UUID uuid : tenants) {
            list.add(NbtHelper.fromUuid(uuid));
        }
        nbt.put("Tenants", list);
        nbt.putInt("MovedIn", movedIn);

        if (!companions.isEmpty()) {
            NbtList companionList = new NbtList();
            for (UUID uuid : companions) {
                companionList.add(NbtHelper.fromUuid(uuid));
            }
            nbt.put("Companions", companionList);
        }

        if (!homes.isEmpty()) {
            NbtList homeList = new NbtList();
            for (Map.Entry<UUID, BlockPos> entry : homes.entrySet()) {
                NbtCompound home = new NbtCompound();
                home.putUuid("Tenant", entry.getKey());
                home.putLong("Pos", entry.getValue().asLong());
                homeList.add(home);
            }
            nbt.put("Homes", homeList);
        }

        if (leader != null) {
            nbt.putUuid("Leader", leader);
        }

        nbt.putLong("LastDeath", lastDeath);
        nbt.putLong("LastDawn", lastDawn);
        nbt.putBoolean("Dropped", dropped);
        nbt.putInt("SpawnTries", spawnTries);

        if (box != null) {
            nbt.putIntArray("Box", new int[]{box.getMinX(), box.getMinY(), box.getMinZ(),
                    box.getMaxX(), box.getMaxY(), box.getMaxZ()});
        }
    }

    public static SiteRecord fromNbt(NbtCompound nbt) {
        SiteRecord record = new SiteRecord();
        record.structure = nbt.getString("Structure");
        record.variant = Variant.fromId(nbt.getString("Variant"));
        record.spawned = nbt.getBoolean("Spawned");
        record.resolved = nbt.getBoolean("Resolved");
        NbtList list = nbt.getList("Tenants", NbtElement.INT_ARRAY_TYPE);
        for (int i = 0; i < list.size(); i++) {
            UUID uuid = readUuid(list.get(i));

            if (uuid != null) {
                record.tenants.add(uuid);
            }
        }

        record.movedIn = nbt.contains("MovedIn", NbtElement.INT_TYPE) ? nbt.getInt("MovedIn") : record.tenants.size();

        NbtList companionList = nbt.getList("Companions", NbtElement.INT_ARRAY_TYPE);
        for (int i = 0; i < companionList.size(); i++) {
            UUID uuid = readUuid(companionList.get(i));

            if (uuid != null) {
                record.companions.add(uuid);
            }
        }

        if (nbt.containsUuid("Leader")) {
            record.leader = nbt.getUuid("Leader");
        }

        record.lastDeath = nbt.contains("LastDeath", NbtElement.LONG_TYPE) ? nbt.getLong("LastDeath") : NO_TIME;
        record.lastDawn = nbt.contains("LastDawn", NbtElement.LONG_TYPE) ? nbt.getLong("LastDawn") : NO_TIME;
        record.dropped = nbt.getBoolean("Dropped");
        record.spawnTries = nbt.getInt("SpawnTries");
        record.empty = nbt.getBoolean("Empty");
        record.lit = nbt.getBoolean("Lit");
        record.lootChests = nbt.getBoolean("LootChests");

        for (long packed : nbt.getLongArray("Lights")) {
            record.lights.add(BlockPos.fromLong(packed));
        }

        for (int piece : nbt.getIntArray("LitPieces")) {
            record.litPieces.add(piece);
        }

        for (long packed : nbt.getLongArray("Beds")) {
            record.beds.add(BlockPos.fromLong(packed));
        }

        for (int piece : nbt.getIntArray("FurnishedPieces")) {
            record.furnishedPieces.add(piece);
        }

        record.changes.readNbt(nbt, "Changes");

        NbtList homes = nbt.getList("Homes", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < homes.size(); i++) {
            NbtCompound home = homes.getCompound(i);

            if (home.containsUuid("Tenant") && home.contains("Pos", NbtElement.LONG_TYPE)) {
                record.homes.put(home.getUuid("Tenant"), BlockPos.fromLong(home.getLong("Pos")));
            }
        }

        int[] box = nbt.getIntArray("Box");

        if (box.length == 6) {
            record.box = new BlockBox(box[0], box[1], box[2], box[3], box[4], box[5]);
        }

        return record;
    }

    public void addTenant(UUID uuid, BlockPos home) {
        tenants.add(uuid);
        homes.put(uuid, home);
        movedIn = Math.max(movedIn, tenants.size());
    }

    /// Dead tenants leave the list, so the size of the cast is kept apart.
    public int movedIn() {
        return Math.max(movedIn, tenants.size());
    }

    public void addCompanion(UUID uuid) {
        if (!companions.contains(uuid)) {
            companions.add(uuid);
        }
    }

    public void clearTenants() {
        tenants.clear();
        homes.clear();
        movedIn = 0;
    }

    public void removeTenant(UUID uuid) {
        tenants.remove(uuid);
        homes.remove(uuid);
    }

    public void replaceTenant(UUID previous, UUID next) {
        int index = tenants.indexOf(previous);

        if (index < 0) {
            return;
        }

        tenants.set(index, next);
        BlockPos home = homes.remove(previous);

        if (home != null) {
            homes.put(next, home);
        }
    }

    @Nullable
    public BlockPos home(UUID uuid) {
        return homes.get(uuid);
    }

    public void setHome(UUID uuid, BlockPos home) {
        homes.put(uuid, home);
    }

    private static long[] pack(List<BlockPos> positions) {
        long[] packed = new long[positions.size()];
        for (int i = 0; i < packed.length; i++) {
            packed[i] = positions.get(i).asLong();
        }
        return packed;
    }

    @Nullable
    private static UUID readUuid(NbtElement element) {
        try {
            return NbtHelper.toUuid(element);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
