package com.lion.wayfarerslandmarks.state;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.PersistentState;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class LandmarkVisitState extends PersistentState {
    public static final String ID = "wayfarers_landmarks_visits";

    private final Map<String, Map<UUID, Long>> visits = new HashMap<>();

    public static LandmarkVisitState get(ServerWorld world) {
        return world.getPersistentStateManager().getOrCreate(LandmarkVisitState::fromNbt, LandmarkVisitState::new, ID);
    }

    public boolean shouldShow(String key, UUID player, long nowTick, long cooldownTicks) {
        Map<UUID, Long> perPlayer = visits.get(key);
        if (perPlayer == null) return true;
        Long lastVisit = perPlayer.get(player);
        if (lastVisit == null) return true;
        return cooldownTicks > 0 && nowTick - lastVisit >= cooldownTicks;
    }

    public void recordVisit(String key, UUID player, long nowTick) {
        visits.computeIfAbsent(key, k -> new HashMap<>()).put(player, nowTick);
        markDirty();
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt) {
        NbtList entries = new NbtList();
        for (Map.Entry<String, Map<UUID, Long>> entry : visits.entrySet()) {
            NbtCompound entryNbt = new NbtCompound();
            entryNbt.putString("Key", entry.getKey());
            NbtList players = new NbtList();
            for (Map.Entry<UUID, Long> playerEntry : entry.getValue().entrySet()) {
                NbtCompound playerNbt = new NbtCompound();
                playerNbt.putUuid("Player", playerEntry.getKey());
                playerNbt.putLong("Tick", playerEntry.getValue());
                players.add(playerNbt);
            }
            entryNbt.put("Players", players);
            entries.add(entryNbt);
        }
        nbt.put("Visits", entries);
        return nbt;
    }

    public static LandmarkVisitState fromNbt(NbtCompound nbt) {
        LandmarkVisitState state = new LandmarkVisitState();
        NbtList entries = nbt.getList("Visits", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < entries.size(); i++) {
            NbtCompound entryNbt = entries.getCompound(i);
            Map<UUID, Long> perPlayer = new HashMap<>();
            NbtList players = entryNbt.getList("Players", NbtElement.COMPOUND_TYPE);
            for (int j = 0; j < players.size(); j++) {
                NbtCompound playerNbt = players.getCompound(j);
                if (!playerNbt.containsUuid("Player")) continue;
                perPlayer.put(playerNbt.getUuid("Player"), playerNbt.getLong("Tick"));
            }
            state.visits.put(entryNbt.getString("Key"), perPlayer);
        }
        return state;
    }
}
