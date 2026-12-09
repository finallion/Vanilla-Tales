package com.lion.bondedpairs;

import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.network.ServerPlayerEntity;

public final class BondLoot {
    private BondLoot() {}

    public static void maybeDoubleLoot(
            MobEntity mob,
            DamageSource damageSource,
            ThreadLocal<Boolean> guard,
            Runnable dropAgain
    ) {
        if (guard.get() || !BondLookup.canDoubleLoot(mob)) {
            return;
        }

        if (damageSource.getAttacker() instanceof ServerPlayerEntity killer) {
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
