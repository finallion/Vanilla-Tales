package com.lion.bondedpairs;

import com.lion.bondedpairs.access.BondedPairAccess;
import com.lion.bondedpairs.config.BondedPairsConfig;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.world.ServerWorld;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public final class BondLookup {
    private BondLookup() {}

    @Nullable
    public static MobEntity partner(MobEntity mob) {
        UUID partnerId = ((BondedPairAccess) mob).bondedPairs$getPartner();

        if (partnerId == null || !(mob.getEntityWorld() instanceof ServerWorld serverWorld)) {
            return null;
        }

        Entity partnerEntity = serverWorld.getEntity(partnerId);

        if (!(partnerEntity instanceof MobEntity partner) || !partner.isAlive()) {
            return null;
        }

        return mob.getUuid().equals(((BondedPairAccess) partner).bondedPairs$getPartner()) ? partner : null;
    }

    public static boolean inVengeance(MobEntity mob) {
        long until = ((BondedPairAccess) mob).bondedPairs$getVengeanceUntil();

        if (until <= 0) {
            return false;
        }

        return mob.getEntityWorld() instanceof ServerWorld serverWorld && serverWorld.getTime() < until;
    }

    public static boolean canDoubleLoot(MobEntity mob) {
        long until = ((BondedPairAccess) mob).bondedPairs$getVengeanceUntil();

        if (until <= 0 || !(mob.getEntityWorld() instanceof ServerWorld serverWorld)) {
            return false;
        }

        long now = serverWorld.getTime();
        long start = until - (long) BondedPairsConfig.get().vengeanceSeconds * 20L;
        return now < until && now > start;
    }
}
