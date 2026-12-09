package com.lion.ghostcrews.wreck;

import com.mojang.serialization.Codec;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

public class WreckState extends SavedData {
    public static final String ID = "ghost_crews_wrecks";
    private static final Codec<WreckState> CODEC = CompoundTag.CODEC.xmap(WreckState::fromNbt, WreckState::toNbt);
    private static final SavedDataType<WreckState> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath("ghost_crews", ID), WreckState::new, CODEC, null);

    private final Map<Long, WreckRecord> wrecks = new LinkedHashMap<>();

    public static WreckState get(ServerLevel world) {
        return LegacyStateFile.getOrCreate(world, TYPE, ID);
    }

    public WreckRecord record(long key) {
        return wrecks.computeIfAbsent(key, k -> new WreckRecord());
    }

    /// Looks up a record without creating one, so crafted wreck keys cannot plant empty records.
    public WreckRecord peek(long key) {
        return wrecks.get(key);
    }

    public CompoundTag toNbt() {
        CompoundTag nbt = new CompoundTag();
        ListTag list = new ListTag();
        for (Map.Entry<Long, WreckRecord> entry : wrecks.entrySet()) {
            CompoundTag wreckNbt = new CompoundTag();
            wreckNbt.putLong("Key", entry.getKey());
            entry.getValue().writeNbt(wreckNbt);
            list.add(wreckNbt);
        }
        nbt.put("Wrecks", list);
        return nbt;
    }

    public static WreckState fromNbt(CompoundTag nbt) {
        WreckState state = new WreckState();
        ListTag list = nbt.getListOrEmpty("Wrecks");
        for (int i = 0; i < list.size(); i++) {
            CompoundTag wreckNbt = list.getCompoundOrEmpty(i);
            state.wrecks.put(wreckNbt.getLongOr("Key", 0L), WreckRecord.fromNbt(wreckNbt));
        }
        return state;
    }
}
