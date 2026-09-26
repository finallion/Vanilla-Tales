package com.lion.bondedpairs.access;

import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public interface BondedPairAccess {
    @Nullable
    UUID bondedPairs$getPartner();

    void bondedPairs$setPartner(@Nullable UUID partner);

    long bondedPairs$getVengeanceUntil();

    void bondedPairs$setVengeanceUntil(long tick);

    @Nullable
    UUID bondedPairs$getFirstKiller();

    void bondedPairs$setFirstKiller(@Nullable UUID killer);
}
