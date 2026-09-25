package com.lion.bondedpairs;

import com.lion.bondedpairs.access.BondedPairAccess;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;

public final class BondPairing {
    private BondPairing() {}

    public static String bond(ServerWorld world, MobEntity a, MobEntity b) {
        String name = BondNames.random(world.random);
        a.setCustomName(Text.literal(name));
        a.setCustomNameVisible(false);
        b.setCustomName(Text.literal(name));
        b.setCustomNameVisible(false);
        ((BondedPairAccess) a).bondedPairs$setPartner(b.getUuid());
        ((BondedPairAccess) b).bondedPairs$setPartner(a.getUuid());
        return name;
    }
}
