package com.lion.raidaftermath.state;

import net.minecraft.nbt.NbtCompound;

public final class DamageRecord {
    public final long pos;
    public final NbtCompound state;
    public final long villageKey;
    public final int houseId;
    public final boolean dropOwed;
    public long notBeforeTick;
    public long canPlaceAtFailSinceTick;
    public long unrepairedTicks;

    public DamageRecord(long pos, NbtCompound state, long villageKey, int houseId, long notBeforeTick, long canPlaceAtFailSinceTick, long unrepairedTicks, boolean dropOwed) {
        this.pos = pos;
        this.state = state;
        this.villageKey = villageKey;
        this.houseId = houseId;
        this.notBeforeTick = notBeforeTick;
        this.canPlaceAtFailSinceTick = canPlaceAtFailSinceTick;
        this.unrepairedTicks = unrepairedTicks;
        this.dropOwed = dropOwed;
    }
}
