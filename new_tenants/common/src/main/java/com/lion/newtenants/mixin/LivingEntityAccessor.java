package com.lion.newtenants.mixin;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
    @Accessor("attackingPlayer")
    PlayerEntity newTenants$getAttackingPlayer();

    @Accessor("playerHitTimer")
    int newTenants$getPlayerHitTimer();
}
