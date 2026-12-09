package com.lion.wayfarerslandmarks.state;

import com.lion.wayfarerslandmarks.config.WayfarersLandmarksConfig;
import com.mojang.serialization.Codec;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class LandmarkVisitState extends PersistentState {
    public static final String ID = "wayfarers_landmarks_visits";
    private static final int MAX_ENTRIES_PER_PLAYER = 2048;
    private static final Codec<LandmarkVisitState> CODEC =
            NbtCompound.CODEC.xmap(LandmarkVisitState::fromNbt, LandmarkVisitState::toNbt);
    private static final PersistentStateType<LandmarkVisitState> TYPE =
            new PersistentStateType<>(ID, LandmarkVisitState::new, CODEC, null);

    private final Map<String, Map<UUID, Long>> visits = new HashMap<>();
    private long lastKnownTick;

    public static LandmarkVisitState get(ServerWorld world) {
        return world.getPersistentStateManager().getOrCreate(TYPE);
    }

    public boolean shouldShow(String key, UUID player, long nowTick, long cooldownTicks) {
        Map<UUID, Long> perPlayer = visits.get(key);

        if (perPlayer == null) {
            return true;
        }

        Long lastVisit = perPlayer.get(player);

        if (lastVisit == null) {
            return true;
        }

        return cooldownTicks > 0 && nowTick - lastVisit >= cooldownTicks;
    }

    public void recordVisit(String key, UUID player, long nowTick) {
        visits.computeIfAbsent(key, k -> new HashMap<>()).put(player, nowTick);
        lastKnownTick = nowTick;
        markDirty();
    }

    public NbtCompound toNbt() {
        prune();
        NbtCompound nbt = new NbtCompound();
        NbtList entries = new NbtList();
        for (Map.Entry<String, Map<UUID, Long>> entry : visits.entrySet()) {
            NbtCompound entryNbt = new NbtCompound();
            entryNbt.putString("Key", entry.getKey());
            NbtList players = new NbtList();
            for (Map.Entry<UUID, Long> playerEntry : entry.getValue().entrySet()) {
                NbtCompound playerNbt = new NbtCompound();
                playerNbt.put("Player", Uuids.INT_STREAM_CODEC, playerEntry.getKey());
                playerNbt.putLong("Tick", playerEntry.getValue());
                players.add(playerNbt);
            }
            entryNbt.put("Players", players);
            entries.add(entryNbt);
        }
        nbt.put("Visits", entries);
        return nbt;
    }

    /// Keeps the visit log bounded on save, so a long-running server never grows it without limit.
    private void prune() {
        long cooldownTicks = WayfarersLandmarksConfig.get().showAgainAfterMinutes * 60L * 20L;

        if (cooldownTicks > 0) {
            pruneExpired(cooldownTicks);
        } else {
            prunePerPlayerCap();
        }
    }

    private void pruneExpired(long cooldownTicks) {
        Iterator<Map<UUID, Long>> keyIt = visits.values().iterator();
        while (keyIt.hasNext()) {
            Map<UUID, Long> perPlayer = keyIt.next();
            perPlayer.values().removeIf(tick -> lastKnownTick - tick >= cooldownTicks);

            if (perPlayer.isEmpty()) {
                keyIt.remove();
            }
        }
    }

    private void prunePerPlayerCap() {
        Map<UUID, List<Map.Entry<String, Long>>> byPlayer = new HashMap<>();
        for (Map.Entry<String, Map<UUID, Long>> entry : visits.entrySet()) {
            for (Map.Entry<UUID, Long> playerEntry : entry.getValue().entrySet()) {
                byPlayer.computeIfAbsent(playerEntry.getKey(), k -> new ArrayList<>())
                        .add(Map.entry(entry.getKey(), playerEntry.getValue()));
            }
        }
        for (Map.Entry<UUID, List<Map.Entry<String, Long>>> playerEntries : byPlayer.entrySet()) {
            List<Map.Entry<String, Long>> sorted = playerEntries.getValue();

            if (sorted.size() <= MAX_ENTRIES_PER_PLAYER) {
                continue;
            }

            sorted.sort(Map.Entry.comparingByValue());
            int toRemove = sorted.size() - MAX_ENTRIES_PER_PLAYER;
            for (int i = 0; i < toRemove; i++) {
                Map<UUID, Long> perPlayer = visits.get(sorted.get(i).getKey());

                if (perPlayer == null) {
                    continue;
                }

                perPlayer.remove(playerEntries.getKey());

                if (perPlayer.isEmpty()) {
                    visits.remove(sorted.get(i).getKey());
                }
            }
        }
    }

    private static LandmarkVisitState fromNbt(NbtCompound nbt) {
        LandmarkVisitState state = new LandmarkVisitState();
        NbtList entries = nbt.getListOrEmpty("Visits");
        for (int i = 0; i < entries.size(); i++) {
            NbtCompound entryNbt = entries.getCompoundOrEmpty(i);
            Map<UUID, Long> perPlayer = new HashMap<>();
            NbtList players = entryNbt.getListOrEmpty("Players");
            for (int j = 0; j < players.size(); j++) {
                NbtCompound playerNbt = players.getCompoundOrEmpty(j);
                UUID player = playerNbt.get("Player", Uuids.INT_STREAM_CODEC).orElse(null);

                if (player == null) {
                    continue;
                }

                long tick = playerNbt.getLong("Tick", 0L);
                perPlayer.put(player, tick);
                state.lastKnownTick = Math.max(state.lastKnownTick, tick);
            }
            state.visits.put(entryNbt.getString("Key", ""), perPlayer);
        }
        return state;
    }
}
