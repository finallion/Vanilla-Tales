package com.lion.bondedpairs;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import org.jetbrains.annotations.Nullable;

/// Aggro spreads to the partner only for a target the partner could attack on its own.
public final class BondAggro {
    private BondAggro() {}

    public static void shareToPartner(Mob self, @Nullable LivingEntity target, ThreadLocal<Boolean> guard) {
        if (guard.get() || target == null || target == self) {
            return;
        }

        if (!(self.level() instanceof ServerLevel world)) {
            return;
        }

        Mob partner = BondLookup.partner(self);

        if (partner == null || target == partner || partner.getTarget() != null) {
            return;
        }

        if (!TargetingConditions.forCombat().ignoreLineOfSight().test(world, partner, target)) {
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
