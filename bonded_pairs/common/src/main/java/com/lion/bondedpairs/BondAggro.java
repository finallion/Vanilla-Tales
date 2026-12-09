package com.lion.bondedpairs;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.TargetPredicate;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.world.ServerWorld;
import org.jetbrains.annotations.Nullable;

/// Aggro spreads to the partner only for a target the partner could attack on its own.
public final class BondAggro {
    private BondAggro() {}

    public static void shareToPartner(MobEntity self, @Nullable LivingEntity target, ThreadLocal<Boolean> guard) {
        if (guard.get() || target == null || target == self) {
            return;
        }

        if (!(self.getEntityWorld() instanceof ServerWorld world)) {
            return;
        }

        MobEntity partner = BondLookup.partner(self);

        if (partner == null || target == partner || partner.getTarget() != null) {
            return;
        }

        if (!TargetPredicate.createAttackable().ignoreVisibility().test(world, partner, target)) {
            return;
        }

        guard.set(true);
        try {
            partner.setTarget(target);
        } finally {
            guard.set(false);
        }
    }
}
