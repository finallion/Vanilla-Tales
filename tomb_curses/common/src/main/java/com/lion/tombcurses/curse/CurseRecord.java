package com.lion.tombcurses.curse;

import net.minecraft.nbt.NbtCompound;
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
            nbt.putUuid("Mummy", mummy);
        }

        nbt.putLong("Temple", temple);
        nbt.putString("MummyName", mummyName);
        nbt.putLong("LastMoveTick", lastMoveTick);
        nbt.putLong("IdleSince", idleSince);
    }

    public static CurseRecord fromNbt(NbtCompound nbt) {
        CurseRecord record = new CurseRecord();
        record.mummy = nbt.containsUuid("Mummy") ? nbt.getUuid("Mummy") : null;
        record.temple = nbt.getLong("Temple");
        String name = nbt.getString("MummyName");
        record.mummyName = name.isEmpty() ? MummyNames.forTemple(record.temple) : name;
        record.lastMoveTick = nbt.getLong("LastMoveTick");
        record.idleSince = nbt.getLong("IdleSince");
        return record;
    }
}
