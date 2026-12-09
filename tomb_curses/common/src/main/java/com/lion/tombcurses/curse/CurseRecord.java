package com.lion.tombcurses.curse;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.Uuids;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public class CurseRecord {
    @Nullable
    public UUID mummy;
    public long temple;
    public String mummyName = "";
    public long lastMoveTick;
    public long idleSince;

    public void writeNbt(NbtCompound nbt) {
        if (mummy != null) {
            nbt.put("Mummy", Uuids.INT_STREAM_CODEC, mummy);
        }

        nbt.putLong("Temple", temple);
        nbt.putString("MummyName", mummyName);
        nbt.putLong("LastMoveTick", lastMoveTick);
        nbt.putLong("IdleSince", idleSince);
    }

    public static CurseRecord fromNbt(NbtCompound nbt) {
        CurseRecord record = new CurseRecord();
        record.mummy = nbt.get("Mummy", Uuids.INT_STREAM_CODEC).orElse(null);
        record.temple = nbt.getLong("Temple", 0L);
        String name = nbt.getString("MummyName", "");
        record.mummyName = name.isEmpty() ? MummyNames.forTemple(record.temple) : name;
        record.lastMoveTick = nbt.getLong("LastMoveTick", 0L);
        record.idleSince = nbt.getLong("IdleSince", 0L);
        return record;
    }
}
