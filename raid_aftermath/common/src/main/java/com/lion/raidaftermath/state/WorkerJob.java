package com.lion.raidaftermath.state;

final class WorkerJob {
    final long villageKey;
    final long pos;
    final long standPos;
    int ticksSinceAssigned;
    int ticksNearPos;

    WorkerJob(long villageKey, long pos, long standPos) {
        this.villageKey = villageKey;
        this.pos = pos;
        this.standPos = standPos;
    }
}
