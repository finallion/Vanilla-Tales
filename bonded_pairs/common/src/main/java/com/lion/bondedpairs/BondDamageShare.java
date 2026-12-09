package com.lion.bondedpairs;

import com.lion.bondedpairs.config.BondedPairsConfig;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.world.ServerWorld;
import org.jetbrains.annotations.Nullable;

/// The partner takes its share on RETURN, only if the head-recorded hit actually landed.
public final class BondDamageShare {
    private BondDamageShare() {}

    public record Pending(MobEntity partner, float share) {}

    @Nullable
    public static Pending note(MobEntity mob, DamageSource source, float amount, ThreadLocal<Boolean> sharing) {
        if (sharing.get()) {
            return null;
        }

        if (source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return null;
        }

        if (source.getAttacker() == null && source.getSource() == null) {
            return null;
        }

        MobEntity partner = BondLookup.partner(mob);

        if (partner == null) {
            return null;
        }

        return new Pending(partner, amount * (float) BondedPairsConfig.get().partnerShare);
    }

    public static void apply(
            @Nullable MobEntity partner,
            float share,
            boolean damageApplied,
            ServerWorld world,
            DamageSource source,
            ThreadLocal<Boolean> sharing
    ) {
        if (partner == null || !damageApplied) {
            return;
        }

        sharing.set(true);
        int cooldown = partner.timeUntilRegen;
        // The share is not a separate hit, so the partner's damage cooldown must neither absorb nor extend it.
        partner.timeUntilRegen = 0;
        try {
            partner.damage(world, source, share);
        } finally {
            partner.timeUntilRegen = cooldown;
            sharing.set(false);
        }
    }
}
