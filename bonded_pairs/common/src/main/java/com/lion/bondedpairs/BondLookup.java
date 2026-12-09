package com.lion.bondedpairs;

import com.lion.bondedpairs.access.BondedPairAccess;
import com.lion.bondedpairs.config.BondedPairsConfig;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

public final class BondLookup {
    private BondLookup() {}

    @Nullable
    public static Mob partner(Mob mob) {
        UUID partnerId = ((BondedPairAccess) mob).bondedPairs$getPartner();

        if (partnerId == null || !(mob.level() instanceof ServerLevel serverWorld)) {
            return null;
        }

        Entity partnerEntity = serverWorld.getEntity(partnerId);

        if (!(partnerEntity instanceof Mob partner) || !partner.isAlive()) {
            return null;
        }

        return mob.getUUID().equals(((BondedPairAccess) partner).bondedPairs$getPartner()) ? partner : null;
    }

    public static boolean inVengeance(Mob mob) {
        long until = ((BondedPairAccess) mob).bondedPairs$getVengeanceUntil();

        if (until <= 0) {
            return false;
        }

        return mob.level() instanceof ServerLevel serverWorld && serverWorld.getGameTime() < until;
    }

    public static boolean canDoubleLoot(Mob mob) {
        long until = ((BondedPairAccess) mob).bondedPairs$getVengeanceUntil();

        if (until <= 0 || !(mob.level() instanceof ServerLevel serverWorld)) {
            return false;
        }

        long now = serverWorld.getGameTime();
        long start = until - (long) BondedPairsConfig.get().vengeanceSeconds * 20L;
        return now < until && now > start;
    }
}
