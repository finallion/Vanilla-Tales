package com.lion.raidaftermath.state;

final class WorkerJob {
    final long villageKey;
    final long pos;
    final long standPos;
    int idleTicks;
    int ticksNearPos;
    long activeUntilTick;

    WorkerJob(long villageKey, long pos, long standPos) {
        this.villageKey = villageKey;
        this.pos = pos;
        this.standPos = standPos;
    }
}
