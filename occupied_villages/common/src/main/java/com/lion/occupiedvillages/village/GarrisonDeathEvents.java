package com.lion.occupiedvillages.village;

import com.lion.occupiedvillages.access.GarrisonMark;
import com.lion.occupiedvillages.advancement.Advancements;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.raid.Raider;

public final class GarrisonDeathEvents {
    private GarrisonDeathEvents() {}

    public static void onDeath(LivingEntity entity, DamageSource source) {
        if (!(entity instanceof Raider raider) || !(raider.level() instanceof ServerLevel world)) {
            return;
        }

        GarrisonMark mark = (GarrisonMark) raider;

        if (!mark.occupiedVillages$isGarrison()) {
            return;
        }

        long villageKey = mark.occupiedVillages$getGarrisonVillage();
        VillageState.get(world).recordGarrisonDeath(villageKey, raider.getUUID());

        if (mark.occupiedVillages$getRole() != GarrisonRole.LEADER) {
            return;
        }

        ServerPlayer player = GarrisonCredit.resolve(raider, source);

        if (player != null) {
            Advancements.grant(player, "captain_down");
        }
    }
}
