package com.lion.occupiedvillages.api;

import com.lion.occupiedvillages.village.VillageRecord;
import com.lion.occupiedvillages.village.VillageState;
import com.lion.occupiedvillages.village.VillageStatus;
import net.minecraft.entity.Entity;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/// Read-only view for other mods, called by reflection. The key is the village start chunk as ChunkPos.toLong.
public final class OccupationInfo {
    private OccupationInfo() {}

    public static boolean isOccupied(ServerWorld world, long villageKey) {
        VillageRecord record = VillageState.get(world).get(villageKey);
        return record != null && record.status == VillageStatus.OCCUPIED;
    }

    /// Entity type ids of the loaded garrison members, one entry per member.
    public static List<Identifier> garrisonTypes(ServerWorld world, long villageKey) {
        List<Identifier> types = new ArrayList<>();
        VillageRecord record = VillageState.get(world).get(villageKey);

        if (record == null || record.status != VillageStatus.OCCUPIED) {
            return types;
        }

        for (VillageRecord.GarrisonMember member : record.garrison) {
            Entity entity = world.getEntity(member.uuid);

            if (entity != null && entity.isAlive()) {
                types.add(Registries.ENTITY_TYPE.getId(entity.getType()));
            }
        }
        return types;
    }
}
