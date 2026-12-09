package com.lion.bondedpairs;

import com.lion.bondedpairs.config.BondedPairsConfig;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class NaturalBonding {
    public static final TagKey<EntityType<?>> CAN_BOND =
            TagKey.of(RegistryKeys.ENTITY_TYPE, new Identifier(BondedPairs.MOD_ID, "can_bond"));

    private NaturalBonding() {}

    public static void tryBond(ServerWorld world, List<MobEntity> spawned) {
        if (spawned.size() < 2) {
            return;
        }

        Map<EntityType<?>, List<MobEntity>> byType = new HashMap<>();
        for (MobEntity mob : spawned) {
            if (mob.hasCustomName() || !mob.isAlive() || !mob.getType().isIn(CAN_BOND)) {
                continue;
            }

            if (world.getEntity(mob.getUuid()) != mob) {
                continue;
            }

            byType.computeIfAbsent(mob.getType(), type -> new ArrayList<>()).add(mob);
        }
        for (List<MobEntity> group : byType.values()) {
            if (group.size() < 2 || world.random.nextDouble() >= BondedPairsConfig.get().bondChance) {
                continue;
            }

            MobEntity a = group.remove(world.random.nextInt(group.size()));
            MobEntity b = group.remove(world.random.nextInt(group.size()));
            BondPairing.bond(world, a, b);
        }
    }
}
