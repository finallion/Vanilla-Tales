package com.lion.newtenants.site;

import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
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
    public BoundingBox box;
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

    public void writeNbt(CompoundTag nbt) {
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
        ListTag list = new ListTag();
        for (UUID uuid : tenants) {
            list.add(new IntArrayTag(UUIDUtil.uuidToIntArray(uuid)));
        }
        nbt.put("Tenants", list);
        nbt.putInt("MovedIn", movedIn);

        if (!companions.isEmpty()) {
            ListTag companionList = new ListTag();
            for (UUID uuid : companions) {
                companionList.add(new IntArrayTag(UUIDUtil.uuidToIntArray(uuid)));
            }
            nbt.put("Companions", companionList);
        }

        if (!homes.isEmpty()) {
            ListTag homeList = new ListTag();
            for (Map.Entry<UUID, BlockPos> entry : homes.entrySet()) {
                CompoundTag home = new CompoundTag();
                home.store("Tenant", UUIDUtil.CODEC, entry.getKey());
                home.putLong("Pos", entry.getValue().asLong());
                homeList.add(home);
            }
            nbt.put("Homes", homeList);
        }

        if (leader != null) {
            nbt.store("Leader", UUIDUtil.CODEC, leader);
        }

        nbt.putLong("LastDeath", lastDeath);
        nbt.putLong("LastDawn", lastDawn);
        nbt.putBoolean("Dropped", dropped);
        nbt.putInt("SpawnTries", spawnTries);

        if (box != null) {
            nbt.putIntArray("Box", new int[]{box.minX(), box.minY(), box.minZ(),
                    box.maxX(), box.maxY(), box.maxZ()});
        }
    }

    public static SiteRecord fromNbt(CompoundTag nbt) {
        SiteRecord record = new SiteRecord();
        record.structure = nbt.getStringOr("Structure", "");
        record.variant = Variant.fromId(nbt.getStringOr("Variant", ""));
        record.spawned = nbt.getBooleanOr("Spawned", false);
        record.resolved = nbt.getBooleanOr("Resolved", false);
        ListTag list = nbt.getListOrEmpty("Tenants");
        for (int i = 0; i < list.size(); i++) {
            UUID uuid = list.getIntArray(i).filter(array -> array.length == 4).map(UUIDUtil::uuidFromIntArray).orElse(null);

            if (uuid != null) {
                record.tenants.add(uuid);
            }
        }

        record.movedIn = nbt.getInt("MovedIn").orElse(record.tenants.size());

        ListTag companionList = nbt.getListOrEmpty("Companions");
        for (int i = 0; i < companionList.size(); i++) {
            UUID uuid = companionList.getIntArray(i).filter(array -> array.length == 4).map(UUIDUtil::uuidFromIntArray).orElse(null);

            if (uuid != null) {
                record.companions.add(uuid);
            }
        }

        record.leader = nbt.read("Leader", UUIDUtil.CODEC).orElse(null);
        record.lastDeath = nbt.getLong("LastDeath").orElse(NO_TIME);
        record.lastDawn = nbt.getLong("LastDawn").orElse(NO_TIME);
        record.dropped = nbt.getBooleanOr("Dropped", false);
        record.spawnTries = nbt.getIntOr("SpawnTries", 0);
        record.empty = nbt.getBooleanOr("Empty", false);
        record.lit = nbt.getBooleanOr("Lit", false);
        record.lootChests = nbt.getBooleanOr("LootChests", false);

        for (long packed : nbt.getLongArray("Lights").orElse(new long[0])) {
            record.lights.add(BlockPos.of(packed));
        }

        for (int piece : nbt.getIntArray("LitPieces").orElse(new int[0])) {
            record.litPieces.add(piece);
        }

        for (long packed : nbt.getLongArray("Beds").orElse(new long[0])) {
            record.beds.add(BlockPos.of(packed));
        }

        for (int piece : nbt.getIntArray("FurnishedPieces").orElse(new int[0])) {
            record.furnishedPieces.add(piece);
        }

        record.changes.readNbt(nbt, "Changes");

        ListTag homes = nbt.getListOrEmpty("Homes");
        for (int i = 0; i < homes.size(); i++) {
            CompoundTag home = homes.getCompoundOrEmpty(i);
            UUID tenant = home.read("Tenant", UUIDUtil.CODEC).orElse(null);
            Optional<Long> pos = home.getLong("Pos");

            if (tenant != null && pos.isPresent()) {
                record.homes.put(tenant, BlockPos.of(pos.get()));
            }
        }

        int[] box = nbt.getIntArray("Box").orElse(new int[0]);

        if (box.length == 6) {
            record.box = new BoundingBox(box[0], box[1], box[2], box[3], box[4], box[5]);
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
