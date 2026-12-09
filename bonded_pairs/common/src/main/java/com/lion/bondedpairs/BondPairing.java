package com.lion.bondedpairs;

import com.lion.bondedpairs.access.BondedPairAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;

public final class BondPairing {
    private BondPairing() {}

    public static String bond(ServerLevel world, Mob a, Mob b) {
        String name = BondNames.random(world.getRandom());
        a.setCustomName(Component.literal(name));
        a.setCustomNameVisible(false);
        b.setCustomName(Component.literal(name));
        b.setCustomNameVisible(false);
        ((BondedPairAccess) a).bondedPairs$setPartner(b.getUUID());
        ((BondedPairAccess) b).bondedPairs$setPartner(a.getUUID());
        return name;
    }
}
