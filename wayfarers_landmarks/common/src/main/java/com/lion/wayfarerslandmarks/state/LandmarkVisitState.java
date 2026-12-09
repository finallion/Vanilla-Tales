package com.lion.wayfarerslandmarks.state;

import com.lion.wayfarerslandmarks.config.WayfarersLandmarksConfig;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

public class LandmarkVisitState extends SavedData {
    public static final String ID = "wayfarers_landmarks_visits";
    private static final int MAX_ENTRIES_PER_PLAYER = 2048;
    private static final Codec<LandmarkVisitState> CODEC =
            CompoundTag.CODEC.xmap(LandmarkVisitState::fromNbt, LandmarkVisitState::toNbt);
    private static final SavedDataType<LandmarkVisitState> TYPE =
            new SavedDataType<>(Identifier.fromNamespaceAndPath("wayfarers_landmarks", ID), LandmarkVisitState::new, CODEC, null);

    private final Map<String, Map<UUID, Long>> visits = new HashMap<>();
    private long lastKnownTick;

    public static LandmarkVisitState get(ServerLevel world) {
        return LegacyStateFile.getOrCreate(world, TYPE, ID);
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
        setDirty();
    }

    public CompoundTag toNbt() {
        prune();
        CompoundTag nbt = new CompoundTag();
        ListTag entries = new ListTag();
        for (Map.Entry<String, Map<UUID, Long>> entry : visits.entrySet()) {
            CompoundTag entryNbt = new CompoundTag();
            entryNbt.putString("Key", entry.getKey());
            ListTag players = new ListTag();
            for (Map.Entry<UUID, Long> playerEntry : entry.getValue().entrySet()) {
                CompoundTag playerNbt = new CompoundTag();
                playerNbt.store("Player", UUIDUtil.CODEC, playerEntry.getKey());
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

    private static LandmarkVisitState fromNbt(CompoundTag nbt) {
        LandmarkVisitState state = new LandmarkVisitState();
        ListTag entries = nbt.getListOrEmpty("Visits");
        for (int i = 0; i < entries.size(); i++) {
            CompoundTag entryNbt = entries.getCompoundOrEmpty(i);
            Map<UUID, Long> perPlayer = new HashMap<>();
            ListTag players = entryNbt.getListOrEmpty("Players");
            for (int j = 0; j < players.size(); j++) {
                CompoundTag playerNbt = players.getCompoundOrEmpty(j);
                UUID player = playerNbt.read("Player", UUIDUtil.CODEC).orElse(null);

                if (player == null) {
                    continue;
                }

                long tick = playerNbt.getLongOr("Tick", 0L);
                perPlayer.put(player, tick);
                state.lastKnownTick = Math.max(state.lastKnownTick, tick);
            }
            state.visits.put(entryNbt.getStringOr("Key", ""), perPlayer);
        }
        return state;
    }
}
