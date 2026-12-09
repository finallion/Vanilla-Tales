package com.lion.bondedpairs;

import com.lion.bondedpairs.config.BondedPairsConfig;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;

public final class NaturalBonding {
    public static final TagKey<EntityType<?>> CAN_BOND =
            TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(BondedPairs.MOD_ID, "can_bond"));

    private NaturalBonding() {}

    public static void tryBond(ServerLevel world, List<Mob> spawned) {
        if (spawned.size() < 2) {
            return;
        }

        Map<EntityType<?>, List<Mob>> byType = new HashMap<>();
        for (Mob mob : spawned) {
            if (mob.hasCustomName() || !mob.isAlive() || !mob.getType().builtInRegistryHolder().is(CAN_BOND)) {
                continue;
            }

            if (world.getEntity(mob.getUUID()) != mob) {
                continue;
            }

            byType.computeIfAbsent(mob.getType(), type -> new ArrayList<>()).add(mob);
        }
        for (List<Mob> group : byType.values()) {
            if (group.size() < 2 || world.getRandom().nextDouble() >= BondedPairsConfig.get().bondChance) {
                continue;
            }

            Mob a = group.remove(world.getRandom().nextInt(group.size()));
            Mob b = group.remove(world.getRandom().nextInt(group.size()));
            BondPairing.bond(world, a, b);
        }
    }
}
