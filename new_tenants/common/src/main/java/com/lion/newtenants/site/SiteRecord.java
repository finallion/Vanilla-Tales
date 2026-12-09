package com.lion.newtenants.site;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtIntArray;
import net.minecraft.nbt.NbtList;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
            list.add(new NbtIntArray(Uuids.toIntArray(uuid)));
        }
        nbt.put("Tenants", list);
        nbt.putInt("MovedIn", movedIn);

        if (!companions.isEmpty()) {
            NbtList companionList = new NbtList();
            for (UUID uuid : companions) {
                companionList.add(new NbtIntArray(Uuids.toIntArray(uuid)));
            }
            nbt.put("Companions", companionList);
        }

        if (!homes.isEmpty()) {
            NbtList homeList = new NbtList();
            for (Map.Entry<UUID, BlockPos> entry : homes.entrySet()) {
                NbtCompound home = new NbtCompound();
                home.put("Tenant", Uuids.INT_STREAM_CODEC, entry.getKey());
                home.putLong("Pos", entry.getValue().asLong());
                homeList.add(home);
            }
            nbt.put("Homes", homeList);
        }

        if (leader != null) {
            nbt.put("Leader", Uuids.INT_STREAM_CODEC, leader);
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
        record.structure = nbt.getString("Structure", "");
        record.variant = Variant.fromId(nbt.getString("Variant", ""));
        record.spawned = nbt.getBoolean("Spawned", false);
        record.resolved = nbt.getBoolean("Resolved", false);
        NbtList list = nbt.getListOrEmpty("Tenants");
        for (int i = 0; i < list.size(); i++) {
            UUID uuid = list.getIntArray(i).filter(array -> array.length == 4).map(Uuids::toUuid).orElse(null);

            if (uuid != null) {
                record.tenants.add(uuid);
            }
        }

        record.movedIn = nbt.getInt("MovedIn").orElse(record.tenants.size());

        NbtList companionList = nbt.getListOrEmpty("Companions");
        for (int i = 0; i < companionList.size(); i++) {
            UUID uuid = companionList.getIntArray(i).filter(array -> array.length == 4).map(Uuids::toUuid).orElse(null);

            if (uuid != null) {
                record.companions.add(uuid);
            }
        }

        record.leader = nbt.get("Leader", Uuids.INT_STREAM_CODEC).orElse(null);
        record.lastDeath = nbt.getLong("LastDeath").orElse(NO_TIME);
        record.lastDawn = nbt.getLong("LastDawn").orElse(NO_TIME);
        record.dropped = nbt.getBoolean("Dropped", false);
        record.spawnTries = nbt.getInt("SpawnTries", 0);
        record.empty = nbt.getBoolean("Empty", false);
        record.lit = nbt.getBoolean("Lit", false);
        record.lootChests = nbt.getBoolean("LootChests", false);

        for (long packed : nbt.getLongArray("Lights").orElse(new long[0])) {
            record.lights.add(BlockPos.fromLong(packed));
        }

        for (int piece : nbt.getIntArray("LitPieces").orElse(new int[0])) {
            record.litPieces.add(piece);
        }

        for (long packed : nbt.getLongArray("Beds").orElse(new long[0])) {
            record.beds.add(BlockPos.fromLong(packed));
        }

        for (int piece : nbt.getIntArray("FurnishedPieces").orElse(new int[0])) {
            record.furnishedPieces.add(piece);
        }

        record.changes.readNbt(nbt, "Changes");

        NbtList homes = nbt.getListOrEmpty("Homes");
        for (int i = 0; i < homes.size(); i++) {
            NbtCompound home = homes.getCompoundOrEmpty(i);
            UUID tenant = home.get("Tenant", Uuids.INT_STREAM_CODEC).orElse(null);
            Optional<Long> pos = home.getLong("Pos");

            if (tenant != null && pos.isPresent()) {
                record.homes.put(tenant, BlockPos.fromLong(pos.get()));
            }
        }

        int[] box = nbt.getIntArray("Box").orElse(new int[0]);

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
}
