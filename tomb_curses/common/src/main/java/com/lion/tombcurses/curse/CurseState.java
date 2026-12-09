package com.lion.tombcurses.curse;

import com.mojang.serialization.Codec;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

public class CurseState extends SavedData {
    public static final String ID = "tomb_curses_curses";

    private static final Codec<CurseState> CODEC = CompoundTag.CODEC.xmap(CurseState::fromNbt, CurseState::toNbt);
    private static final SavedDataType<CurseState> TYPE =
            new SavedDataType<>(Identifier.fromNamespaceAndPath("tomb_curses", ID), CurseState::new, CODEC, null);

    private final Map<UUID, CurseRecord> curses = new LinkedHashMap<>();
    private final Set<Long> liftedTemples = new HashSet<>();

    public static CurseState get(ServerLevel overworld) {
        return LegacyStateFile.getOrCreate(overworld, TYPE, ID);
    }

    @Nullable
    public CurseRecord peek(UUID player) {
        return curses.get(player);
    }

    public void put(UUID player, CurseRecord record) {
        curses.put(player, record);
        setDirty();
    }

    @Nullable
    public CurseRecord remove(UUID player) {
        CurseRecord removed = curses.remove(player);

        if (removed != null) {
            setDirty();
        }

        return removed;
    }

    public boolean isLifted(long temple) {
        return liftedTemples.contains(temple);
    }

    public void markLifted(long temple) {
        if (liftedTemples.add(temple)) {
            setDirty();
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

    public CompoundTag toNbt() {
        CompoundTag nbt = new CompoundTag();
        ListTag list = new ListTag();
        for (Map.Entry<UUID, CurseRecord> entry : curses.entrySet()) {
            CompoundTag curseNbt = new CompoundTag();
            curseNbt.store("Player", UUIDUtil.CODEC, entry.getKey());
            entry.getValue().writeNbt(curseNbt);
            list.add(curseNbt);
        }
        nbt.put("Curses", list);

        ListTag lifted = new ListTag();
        for (long temple : liftedTemples) {
            CompoundTag templeNbt = new CompoundTag();
            templeNbt.putLong("Temple", temple);
            lifted.add(templeNbt);
        }
        nbt.put("LiftedTemples", lifted);
        return nbt;
    }

    public static CurseState fromNbt(CompoundTag nbt) {
        CurseState state = new CurseState();
        ListTag list = nbt.getListOrEmpty("Curses");
        for (int i = 0; i < list.size(); i++) {
            CompoundTag curseNbt = list.getCompoundOrEmpty(i);
            Optional<UUID> player = curseNbt.read("Player", UUIDUtil.CODEC);

            if (player.isEmpty()) {
                continue;
            }

            state.curses.put(player.get(), CurseRecord.fromNbt(curseNbt));
        }

        ListTag lifted = nbt.getListOrEmpty("LiftedTemples");
        for (int j = 0; j < lifted.size(); j++) {
            state.liftedTemples.add(lifted.getCompoundOrEmpty(j).getLongOr("Temple", 0L));
        }
        return state;
    }
}
