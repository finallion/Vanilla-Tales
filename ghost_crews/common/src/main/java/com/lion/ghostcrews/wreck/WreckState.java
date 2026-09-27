package com.lion.ghostcrews.wreck;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.PersistentState;

import java.util.LinkedHashMap;
import java.util.Map;

public class WreckState extends PersistentState {
    public static final String ID = "ghost_crews_wrecks";
    private static final Type<WreckState> TYPE = new Type<>(WreckState::new,
            (nbt, registries) -> fromNbt(nbt), null);

    private final Map<Long, WreckRecord> wrecks = new LinkedHashMap<>();

    public static WreckState get(ServerWorld world) {
        return world.getPersistentStateManager().getOrCreate(TYPE, ID);
    }

    public WreckRecord record(long key) {
        return wrecks.computeIfAbsent(key, k -> new WreckRecord());
    }

    /// Looks up a record without creating one, so crafted wreck keys cannot plant empty records.
    public WreckRecord peek(long key) {
        return wrecks.get(key);
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registryLookup) {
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
        NbtList list = nbt.getList("Wrecks", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < list.size(); i++) {
            NbtCompound wreckNbt = list.getCompound(i);
            state.wrecks.put(wreckNbt.getLong("Key"), WreckRecord.fromNbt(wreckNbt));
        }
        return state;
    }
}
