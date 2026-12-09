package com.lion.occupiedvillages.village;

import net.minecraft.entity.Entity;
import net.minecraft.entity.Tameable;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.raid.RaiderEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import org.jetbrains.annotations.Nullable;

/// Resolves the player credited for a garrison hit, beyond a direct player attacker.
public final class GarrisonCredit {
    private GarrisonCredit() {}

    @Nullable
    public static ServerPlayerEntity resolve(RaiderEntity raider, DamageSource source) {
        Entity attacker = source.getAttacker();

        if (attacker instanceof ServerPlayerEntity player) {
            return player;
        }

        if (attacker instanceof Tameable tameable && tameable.getOwner() instanceof ServerPlayerEntity owner) {
            return owner;
        }

        if (raider.getPrimeAdversary() instanceof ServerPlayerEntity player) {
            return player;
        }

        return null;
    }
}
