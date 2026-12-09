package com.lion.bondedpairs;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;

public final class BondLoot {
    private BondLoot() {}

    public static void maybeDoubleLoot(
            Mob mob,
            DamageSource damageSource,
            ThreadLocal<Boolean> guard,
            Runnable dropAgain
    ) {
        if (guard.get() || !BondLookup.canDoubleLoot(mob)) {
            return;
        }

        if (damageSource.getEntity() instanceof ServerPlayer killer) {
            BondedPairsAdvancements.grant(killer, "cold_revenge");
        }

        guard.set(true);
        try {
            dropAgain.run();
        } finally {
            guard.set(false);
        }
    }
}
