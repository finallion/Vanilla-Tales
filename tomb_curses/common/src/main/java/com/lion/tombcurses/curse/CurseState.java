package com.lion.tombcurses.curse;

import com.mojang.serialization.Codec;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateType;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public class CurseState extends PersistentState {
    public static final String ID = "tomb_curses_curses";

    private static final Codec<CurseState> CODEC = NbtCompound.CODEC.xmap(CurseState::fromNbt, CurseState::toNbt);
    private static final PersistentStateType<CurseState> TYPE =
            new PersistentStateType<>(ID, CurseState::new, CODEC, null);

    private final Map<UUID, CurseRecord> curses = new LinkedHashMap<>();
    private final Set<Long> liftedTemples = new HashSet<>();

    public static CurseState get(ServerWorld overworld) {
        return overworld.getPersistentStateManager().getOrCreate(TYPE);
    }

    @Nullable
    public CurseRecord peek(UUID player) {
        return curses.get(player);
    }

    public void put(UUID player, CurseRecord record) {
        curses.put(player, record);
        markDirty();
    }

    @Nullable
    public CurseRecord remove(UUID player) {
        CurseRecord removed = curses.remove(player);

        if (removed != null) {
            markDirty();
        }

        return removed;
    }

    public boolean isLifted(long temple) {
        return liftedTemples.contains(temple);
    }

    public void markLifted(long temple) {
        if (liftedTemples.add(temple)) {
            markDirty();
        }
    }

    public List<Map.Entry<UUID, CurseRecord>> entries() {
        return new ArrayList<>(curses.entrySet());
    }

    @Nullable
    public UUID playerOfMummy(UUID mummy) {
        for (Map.Entry<UUID, CurseRecord> entry : curses.entrySet()) {
            if (mummy.equals(entry.getValue().mummy)) {
                return entry.getKey();
            }
        }
        return null;
    }

    public NbtCompound toNbt() {
        NbtCompound nbt = new NbtCompound();
        NbtList list = new NbtList();
        for (Map.Entry<UUID, CurseRecord> entry : curses.entrySet()) {
            NbtCompound curseNbt = new NbtCompound();
            curseNbt.put("Player", Uuids.INT_STREAM_CODEC, entry.getKey());
            entry.getValue().writeNbt(curseNbt);
            list.add(curseNbt);
        }
        nbt.put("Curses", list);

        NbtList lifted = new NbtList();
        for (long temple : liftedTemples) {
            NbtCompound templeNbt = new NbtCompound();
            templeNbt.putLong("Temple", temple);
            lifted.add(templeNbt);
        }
        nbt.put("LiftedTemples", lifted);
        return nbt;
    }

    public static CurseState fromNbt(NbtCompound nbt) {
        CurseState state = new CurseState();
        NbtList list = nbt.getListOrEmpty("Curses");
        for (int i = 0; i < list.size(); i++) {
            NbtCompound curseNbt = list.getCompoundOrEmpty(i);
            Optional<UUID> player = curseNbt.get("Player", Uuids.INT_STREAM_CODEC);

            if (player.isEmpty()) {
                continue;
            }

            state.curses.put(player.get(), CurseRecord.fromNbt(curseNbt));
        }

        NbtList lifted = nbt.getListOrEmpty("LiftedTemples");
        for (int j = 0; j < lifted.size(); j++) {
            state.liftedTemples.add(lifted.getCompoundOrEmpty(j).getLong("Temple", 0L));
        }
        return state;
    }
}
