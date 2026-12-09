package com.lion.bondedpairs;

import com.lion.bondedpairs.access.BondedPairAccess;
import com.lion.bondedpairs.config.BondedPairsConfig;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/// Fabric fires this after loot drops, Forge before; nothing here reads drop state.
public final class BondDeath {
    private BondDeath() {}

    public static void onDeath(LivingEntity self, DamageSource damageSource) {
        if (!(self instanceof MobEntity mob) || !(mob.getEntityWorld() instanceof ServerWorld serverWorld)) {
            return;
        }

        MobEntity partner = BondLookup.partner(mob);
        grantKillAdvancements(mob, partner, damageSource, serverWorld);
        ((BondedPairAccess) mob).bondedPairs$setPartner(null);

        if (partner == null) {
            return;
        }

        ((BondedPairAccess) partner).bondedPairs$setPartner(null);
        int seconds = BondedPairsConfig.get().vengeanceSeconds;
        partner.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, seconds * 20, 1));
        ((BondedPairAccess) partner).bondedPairs$setVengeanceUntil(serverWorld.getTime() + (long) seconds * 20L);
    }

    /// The second death of a pair relies on the survivor's own record, not on the partner link.
    private static void grantKillAdvancements(
            MobEntity mob,
            @Nullable MobEntity partner,
            DamageSource damageSource,
            ServerWorld world
    ) {
        Entity attacker = damageSource.getAttacker();
        UUID partnerId = ((BondedPairAccess) mob).bondedPairs$getPartner();
        // An exploding creeper is already dead, so the alive-partner lookup misses it.
        if (attacker instanceof MobEntity killerPartner && attacker.getUuid().equals(partnerId)) {
            grantFriendlyFire(killerPartner, world);
        }

        if (partner != null && attacker instanceof ServerPlayerEntity killer) {
            ((BondedPairAccess) partner).bondedPairs$setFirstKiller(killer.getUuid());
        }

        if (!(attacker instanceof ServerPlayerEntity killer)) {
            return;
        }

        UUID firstKiller = ((BondedPairAccess) mob).bondedPairs$getFirstKiller();

        if (firstKiller == null || !firstKiller.equals(killer.getUuid())) {
            return;
        }

        BondedPairsAdvancements.grant(killer, "heartbreaker");
        long until = ((BondedPairAccess) mob).bondedPairs$getVengeanceUntil();
        long start = until - (long) BondedPairsConfig.get().vengeanceSeconds * 20L;

        if (until > 0 && world.getTime() == start) {
            BondedPairsAdvancements.grant(killer, "two_birds");
        }
    }

    private static void grantFriendlyFire(MobEntity killerPartner, ServerWorld world) {
        LivingEntity target = killerPartner.getTarget();

        if (target instanceof ServerPlayerEntity player) {
            BondedPairsAdvancements.grant(player, "friendly_fire");
            return;
        }

        for (ServerPlayerEntity player : world.getPlayers(p -> !p.isSpectator() && p.squaredDistanceTo(killerPartner) <= 256.0)) {
            BondedPairsAdvancements.grant(player, "friendly_fire");
        }
    }
}
