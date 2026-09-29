package com.lion.ghostcrews.access;

public interface GhostCrewDrownedAccess {
    boolean ghostCrews$hasWreck();

    long ghostCrews$getWreck();

    int ghostCrews$getCrewIndex();

    void ghostCrews$setWreck(long wreck, int crewIndex);

    void ghostCrews$ensureWalkGoal();
}
