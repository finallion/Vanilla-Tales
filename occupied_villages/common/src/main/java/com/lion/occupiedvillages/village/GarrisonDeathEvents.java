package com.lion.occupiedvillages.village;

import com.lion.occupiedvillages.access.GarrisonMark;
import com.lion.occupiedvillages.advancement.Advancements;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.raid.RaiderEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

/// Reacts to a garrison member's death: drops it from its village record and credits a captain kill.
public final class GarrisonDeathEvents {
    private GarrisonDeathEvents() {}

    public static void onDeath(LivingEntity entity, DamageSource source) {
        if (!(entity instanceof RaiderEntity raider) || !(raider.getWorld() instanceof ServerWorld world)) return;
        GarrisonMark mark = (GarrisonMark) raider;
        if (!mark.occupiedVillages$isGarrison()) return;

        long villageKey = mark.occupiedVillages$getGarrisonVillage();
        VillageState.get(world).recordGarrisonDeath(villageKey, raider.getUuid());

        if (mark.occupiedVillages$getRole() != GarrisonRole.LEADER) return;
        ServerPlayerEntity player = GarrisonCredit.resolve(raider, source);
        if (player != null) {
            Advancements.grant(player, "captain_down");
        }
    }
}
