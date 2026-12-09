package com.lion.tombcurses.curse;

import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;

public class CurseRecord {
    @Nullable
    public UUID mummy;
    public long temple;
    public String mummyName = "";
    public long lastMoveTick;
    public long idleSince;

    public void writeNbt(CompoundTag nbt) {
        if (mummy != null) {
            nbt.store("Mummy", UUIDUtil.CODEC, mummy);
        }

        nbt.putLong("Temple", temple);
        nbt.putString("MummyName", mummyName);
        nbt.putLong("LastMoveTick", lastMoveTick);
        nbt.putLong("IdleSince", idleSince);
    }

    public static CurseRecord fromNbt(CompoundTag nbt) {
        CurseRecord record = new CurseRecord();
        record.mummy = nbt.read("Mummy", UUIDUtil.CODEC).orElse(null);
        record.temple = nbt.getLongOr("Temple", 0L);
        String name = nbt.getStringOr("MummyName", "");
        record.mummyName = name.isEmpty() ? MummyNames.forTemple(record.temple) : name;
        record.lastMoveTick = nbt.getLongOr("LastMoveTick", 0L);
        record.idleSince = nbt.getLongOr("IdleSince", 0L);
        return record;
    }
}
