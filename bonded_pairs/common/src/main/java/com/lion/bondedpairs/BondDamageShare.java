package com.lion.bondedpairs;

import com.lion.bondedpairs.config.BondedPairsConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.Nullable;

/// The partner takes its share on RETURN, only if the head-recorded hit actually landed.
public final class BondDamageShare {
    private BondDamageShare() {}

    public record Pending(Mob partner, float share) {}

    @Nullable
    public static Pending note(Mob mob, DamageSource source, float amount, ThreadLocal<Boolean> sharing) {
        if (sharing.get()) {
            return null;
        }

        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return null;
        }

        if (source.getEntity() == null && source.getDirectEntity() == null) {
            return null;
        }

        Mob partner = BondLookup.partner(mob);

        if (partner == null) {
            return null;
        }

        return new Pending(partner, amount * (float) BondedPairsConfig.get().partnerShare);
    }

    public static void apply(
            @Nullable Mob partner,
            float share,
            boolean damageApplied,
            ServerLevel world,
            DamageSource source,
            ThreadLocal<Boolean> sharing
    ) {
        if (partner == null || !damageApplied) {
            return;
        }

        sharing.set(true);
        int cooldown = partner.damageCooldownTime;
        // The share is not a separate hit, so the partner's damage cooldown must neither absorb nor extend it.
        partner.damageCooldownTime = 0;
        try {
            partner.hurtServer(world, source, share);
        } finally {
            partner.damageCooldownTime = cooldown;
            sharing.set(false);
        }
    }
}
