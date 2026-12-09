package com.lion.raidaftermath.state;

import net.minecraft.world.level.block.state.BlockState;

public final class DamageRecord {
    public final long pos;
    public final BlockState state;
    public final long villageKey;
    public final int houseId;
    public long notBeforeTick;
    public long canPlaceAtFailSinceTick;
    public long unrepairedTicks;

    public DamageRecord(
            long pos,
            BlockState state,
            long villageKey,
            int houseId,
            long notBeforeTick,
            long canPlaceAtFailSinceTick,
            long unrepairedTicks
    ) {
        this.pos = pos;
        this.state = state;
        this.villageKey = villageKey;
        this.houseId = houseId;
        this.notBeforeTick = notBeforeTick;
        this.canPlaceAtFailSinceTick = canPlaceAtFailSinceTick;
        this.unrepairedTicks = unrepairedTicks;
    }
}
