package com.lion.occupiedvillages.village;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.raid.Raider;
import org.jetbrains.annotations.Nullable;

/// Resolves the player credited for a garrison hit, beyond a direct player attacker.
public final class GarrisonCredit {
    private GarrisonCredit() {}

    @Nullable
    public static ServerPlayer resolve(Raider raider, DamageSource source) {
        Entity attacker = source.getEntity();

        if (attacker instanceof ServerPlayer player) {
            return player;
        }

        if (attacker instanceof OwnableEntity tameable && tameable.getOwner() instanceof ServerPlayer owner) {
            return owner;
        }

        if (raider.getKillCredit() instanceof ServerPlayer player) {
            return player;
        }

        return null;
    }
}
