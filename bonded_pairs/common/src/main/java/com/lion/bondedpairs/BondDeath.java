package com.lion.bondedpairs;

import com.lion.bondedpairs.access.BondedPairAccess;
import com.lion.bondedpairs.config.BondedPairsConfig;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/// Fabric fires this after loot drops, Forge before; nothing here reads drop state.
public final class BondDeath {
    private BondDeath() {}

    public static void onDeath(LivingEntity self, DamageSource damageSource) {
        if (!(self instanceof Mob mob) || !(mob.level() instanceof ServerLevel serverWorld)) {
            return;
        }

        Mob partner = BondLookup.partner(mob);
        grantKillAdvancements(mob, partner, damageSource, serverWorld);
        ((BondedPairAccess) mob).bondedPairs$setPartner(null);

        if (partner == null) {
            return;
        }

        ((BondedPairAccess) partner).bondedPairs$setPartner(null);
        int seconds = BondedPairsConfig.get().vengeanceSeconds;
        partner.addEffect(new MobEffectInstance(MobEffects.SPEED, seconds * 20, 1));
        ((BondedPairAccess) partner).bondedPairs$setVengeanceUntil(serverWorld.getGameTime() + (long) seconds * 20L);
    }

    /// The second death of a pair relies on the survivor's own record, not on the partner link.
    private static void grantKillAdvancements(
            Mob mob,
            @Nullable Mob partner,
            DamageSource damageSource,
            ServerLevel world
    ) {
        Entity attacker = damageSource.getEntity();
        UUID partnerId = ((BondedPairAccess) mob).bondedPairs$getPartner();
        // An exploding creeper is already dead, so the alive-partner lookup misses it.
        if (attacker instanceof Mob killerPartner && attacker.getUUID().equals(partnerId)) {
            grantFriendlyFire(killerPartner, world);
        }

        if (partner != null && attacker instanceof ServerPlayer killer) {
            ((BondedPairAccess) partner).bondedPairs$setFirstKiller(killer.getUUID());
        }

        if (!(attacker instanceof ServerPlayer killer)) {
            return;
        }

        UUID firstKiller = ((BondedPairAccess) mob).bondedPairs$getFirstKiller();

        if (firstKiller == null || !firstKiller.equals(killer.getUUID())) {
            return;
        }

        BondedPairsAdvancements.grant(killer, "heartbreaker");
        long until = ((BondedPairAccess) mob).bondedPairs$getVengeanceUntil();
        long start = until - (long) BondedPairsConfig.get().vengeanceSeconds * 20L;

        if (until > 0 && world.getGameTime() == start) {
            BondedPairsAdvancements.grant(killer, "two_birds");
        }
    }

    private static void grantFriendlyFire(Mob killerPartner, ServerLevel world) {
        LivingEntity target = killerPartner.getTarget();

        if (target instanceof ServerPlayer player) {
            BondedPairsAdvancements.grant(player, "friendly_fire");
            return;
        }

        for (ServerPlayer player : world.getPlayers(p -> !p.isSpectator() && p.distanceToSqr(killerPartner) <= 256.0)) {
            BondedPairsAdvancements.grant(player, "friendly_fire");
        }
    }
}
