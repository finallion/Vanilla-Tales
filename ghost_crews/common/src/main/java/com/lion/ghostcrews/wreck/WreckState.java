package com.lion.ghostcrews.wreck;

import com.mojang.serialization.Codec;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateType;

import java.util.LinkedHashMap;
import java.util.Map;

public class WreckState extends PersistentState {
    public static final String ID = "ghost_crews_wrecks";
    private static final Codec<WreckState> CODEC = NbtCompound.CODEC.xmap(WreckState::fromNbt, WreckState::toNbt);
    private static final PersistentStateType<WreckState> TYPE = new PersistentStateType<>(ID, WreckState::new, CODEC, null);

    private final Map<Long, WreckRecord> wrecks = new LinkedHashMap<>();

    public static WreckState get(ServerWorld world) {
        return world.getPersistentStateManager().getOrCreate(TYPE);
    }

    public WreckRecord record(long key) {
        return wrecks.computeIfAbsent(key, k -> new WreckRecord());
    }

    /// Looks up a record without creating one, so crafted wreck keys cannot plant empty records.
    public WreckRecord peek(long key) {
        return wrecks.get(key);
    }

    public NbtCompound toNbt() {
        NbtCompound nbt = new NbtCompound();
        NbtList list = new NbtList();
        for (Map.Entry<Long, WreckRecord> entry : wrecks.entrySet()) {
            NbtCompound wreckNbt = new NbtCompound();
            wreckNbt.putLong("Key", entry.getKey());
            entry.getValue().writeNbt(wreckNbt);
            list.add(wreckNbt);
        }
        nbt.put("Wrecks", list);
        return nbt;
    }

    public static WreckState fromNbt(NbtCompound nbt) {
        WreckState state = new WreckState();
        NbtList list = nbt.getListOrEmpty("Wrecks");
        for (int i = 0; i < list.size(); i++) {
            NbtCompound wreckNbt = list.getCompoundOrEmpty(i);
            state.wrecks.put(wreckNbt.getLong("Key", 0L), WreckRecord.fromNbt(wreckNbt));
        }
        return state;
    }
}
